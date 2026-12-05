package com.zbank.creditcard.service;

import com.zbank.common.events.CreditCheckRequestedEvent;
import com.zbank.common.events.CreditScoreResultEvent;
import com.zbank.common.kafka.KafkaTopics;
import com.zbank.creditcard.domain.*;
import com.zbank.creditcard.dto.ApplicationDtos.*;
import com.zbank.creditcard.dto.CardDtos.*;
import com.zbank.creditcard.dto.CreateApplicationRequest;
import com.zbank.creditcard.exception.BusinessException;
import com.zbank.creditcard.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class CreditCardWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(CreditCardWorkflowService.class);

    private final CustomerRepository customerRepository;
    private final CreditCardApplicationRepository applicationRepository;
    private final CreditCardRepository creditCardRepository;
    private final AuditLogRepository auditLogRepository;
    private final CardAllocationEngine allocationEngine;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public CreditCardWorkflowService(CustomerRepository customerRepository,
                                     CreditCardApplicationRepository applicationRepository,
                                     CreditCardRepository creditCardRepository,
                                     AuditLogRepository auditLogRepository,
                                     CardAllocationEngine allocationEngine,
                                     KafkaTemplate<String, Object> kafkaTemplate) {
        this.customerRepository = customerRepository;
        this.applicationRepository = applicationRepository;
        this.creditCardRepository = creditCardRepository;
        this.auditLogRepository = auditLogRepository;
        this.allocationEngine = allocationEngine;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Transactional
    public ApplicationSubmitResponse submitApplication(CreateApplicationRequest req) {
        var c = req.customer();
        var e = req.employment();
        var doc = req.identityDocument();

        if (Period.between(c.dateOfBirth(), LocalDate.now()).getYears() < 18) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Applicant must be at least 18 years old");
        }
        if (customerRepository.existsByEmailIgnoreCase(c.email().trim())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Customer with this email already exists");
        }
        if (customerRepository.existsByPhoneNumber(c.phoneNumber().trim())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Customer with this phone number already exists");
        }

        Customer customer = customerRepository.save(new Customer(
                c.firstName(), c.lastName(), c.email(), c.phoneNumber(), c.dateOfBirth(),
                e.employerName(), e.employmentType(), e.annualSalary(), e.currency(),
                doc.documentType(), doc.documentNumber()
        ));

        String appNumber = "APP" + ThreadLocalRandom.current().nextInt(100000, 999999);
        CreditCardApplication app = applicationRepository.save(
                new CreditCardApplication(appNumber, customer, req.existingCreditCardCount()));

        auditLogRepository.save(new AuditLog(
                customer.getId(), null, "APPLICATION_SUBMITTED", "Submitted " + appNumber));

        kafkaTemplate.send(KafkaTopics.CREDIT_CHECK_REQUESTS, app.getId().toString(),
                new CreditCheckRequestedEvent(
                        app.getId(), app.getApplicationNumber(), customer.getId(),
                        customer.getFirstName() + " " + customer.getLastName(),
                        customer.getEmail(), customer.getDocumentType().name(),
                        customer.getDocumentNumber(), customer.getAnnualSalary(),
                        req.existingCreditCardCount(), Instant.now()));

        log.info("Published credit check request for {}", appNumber);
        return new ApplicationSubmitResponse(
                app.getId(), app.getApplicationNumber(), customer.getId(),
                app.getStatus(), "Application submitted successfully");
    }

    @KafkaListener(topics = KafkaTopics.CREDIT_SCORE_RESULTS, groupId = "${spring.kafka.consumer.group-id}")
    @Transactional
    public void handleCreditScoreResult(CreditScoreResultEvent event) {
        CreditCardApplication app = applicationRepository.findById(event.applicationId()).orElse(null);
        if (app == null) return;

        Optional<CardAllocationEngine.AllocationDecision> decision = allocationEngine.decide(event.creditScore());
        if (decision.isEmpty()) {
            String reason = "Additional documents required for credit score " + event.creditScore();
            app.applyScoreAdditionalDocs(event.creditScore(), reason);
            applicationRepository.save(app);
            auditLogRepository.save(new AuditLog(
                    app.getCustomer().getId(), null, "ADDITIONAL_DOCUMENTS_REQUIRED", reason));
            return;
        }

        app.applyScoreApproved(event.creditScore());
        applicationRepository.save(app);
        allocateCardIfAbsent(app, decision.get());
    }

    private CreditCard allocateCardIfAbsent(CreditCardApplication app,
                                            CardAllocationEngine.AllocationDecision decision) {
        return creditCardRepository.findByApplicationId(app.getId()).orElseGet(() -> {
            CreditCard card = creditCardRepository.save(new CreditCard(
                    app,
                    app.getCustomer(),
                    allocationEngine.generateCardNumber(decision.cardType()),
                    decision.cardType(),
                    decision.creditLimit(),
                    allocationEngine.generateFirstTimePin()
            ));
            auditLogRepository.save(new AuditLog(
                    app.getCustomer().getId(), card.getId(), "CARD_ALLOCATED",
                    decision.cardType() + " card allocated with limit " + decision.creditLimit()));
            return card;
        });
    }

    @Transactional
    public ApplyCardResponse applyCard(ApplyCardRequest request) {
        CreditCardApplication app = applicationRepository.findById(request.applicationId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found"));

        if (app.getStatus() == ApplicationStatus.ADDITIONAL_DOCUMENTS_REQUIRED
                || app.getStatus() == ApplicationStatus.REJECTED) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Card cannot be allocated: " + app.getStatus());
        }
        if (app.getCreditScore() == null) {
            throw new BusinessException(HttpStatus.CONFLICT, "Credit check is still in progress");
        }

        var decision = allocationEngine.decide(app.getCreditScore())
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "Score does not qualify for a card"));
        CreditCard card = allocateCardIfAbsent(app, decision);

        app.markCardIssued();
        applicationRepository.save(app);

        return new ApplyCardResponse(
                app.getId(), app.getStatus(), card.getId(),
                card.getCardNumber(), card.getPin(),
                card.getCardType(), card.getCreditLimit(), card.getStatus(),
                "Credit card allocated successfully"
        );
    }

    @Transactional
    public FirstTimeLoginResponse firstTimeLogin(FirstTimeLoginRequest req) {
        if (!req.newPin().equals(req.confirmNewPin())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "newPin and confirmNewPin must match");
        }
        if (req.newPin().equals(req.firstTimePin())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "newPin must differ from firstTimePin");
        }

        CreditCard card = creditCardRepository.findByCardNumber(req.cardNumber().trim())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Credit card not found"));

        if (card.getStatus() != CardStatus.PENDING_ACTIVATION) {
            throw new BusinessException(HttpStatus.CONFLICT, "Card is already activated or blocked");
        }
        if (!card.getPin().equals(req.firstTimePin())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid first time PIN");
        }
        if (!card.getCustomer().getDocumentNumber().equalsIgnoreCase(req.documentId().trim())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Document ID does not match customer records");
        }

        card.activateWithNewPin(req.newPin());
        creditCardRepository.save(card);

        auditLogRepository.save(new AuditLog(
                card.getCustomer().getId(), card.getId(), "PIN_GENERATED",
                "Default PIN changed during first-time login and card activated"));

        return new FirstTimeLoginResponse(
                card.getId(), card.getMaskedCardNumber(), card.getStatus(),
                "PIN_GENERATED", "PIN updated and credit card activated successfully");
    }

    @Transactional(readOnly = true)
    public ApplicationDetailsResponse getApplicationDetails(UUID appId) {
        CreditCardApplication app = applicationRepository.findById(appId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found"));
        Customer c = app.getCustomer();
        CardSummary card = creditCardRepository.findByApplicationId(appId).map(this::toCardSummary).orElse(null);

        return new ApplicationDetailsResponse(
                app.getId(), app.getApplicationNumber(), app.getStatus(), app.getRejectionReason(),
                app.getSubmittedAt(),
                new CustomerSummary(c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getPhoneNumber()),
                app.getCreditScore(), card);
    }

    @Transactional(readOnly = true)
    public CustomerCardsResponse getCustomerCards(UUID customerId) {
        if (!customerRepository.existsById(customerId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Customer not found");
        }
        List<CardSummary> cards = creditCardRepository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(this::toCardSummary)
                .toList();
        return new CustomerCardsResponse(customerId, cards, cards.size());
    }

    @Transactional(readOnly = true)
    public CustomerDetailsResponse getCustomerDetails(UUID customerId) {
        Customer c = customerRepository.findById(customerId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Customer not found"));
        return new CustomerDetailsResponse(
                c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getPhoneNumber(),
                c.getDateOfBirth(), c.getEmployerName(), c.getEmploymentType(),
                c.getAnnualSalary(), c.getCurrency(), c.getDocumentType(),
                c.getDocumentNumberMasked(), c.getCreatedAt());
    }

    private CardSummary toCardSummary(CreditCard card) {
        return new CardSummary(
                card.getId(), card.getMaskedCardNumber(), card.getCardType(),
                card.getCreditLimit(), card.getStatus(), card.getCreatedAt(), card.getActivatedAt());
    }
}
