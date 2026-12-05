package com.zbank.creditcard.service;

import com.zbank.common.events.CreditCheckRequestedEvent;
import com.zbank.common.events.CreditScoreResultEvent;
import com.zbank.common.events.NotificationEvent;
import com.zbank.common.kafka.KafkaTopics;
import com.zbank.creditcard.domain.*;
import com.zbank.creditcard.dto.ApplicationDtos.*;
import com.zbank.creditcard.dto.CardDtos.*;
import com.zbank.creditcard.dto.CreateApplicationRequest;
import com.zbank.creditcard.exception.BusinessException;
import com.zbank.creditcard.repository.*;
import com.zbank.creditcard.security.CryptoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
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
    private final EmploymentRepository employmentRepository;
    private final IdentityDocumentRepository identityDocumentRepository;
    private final CreditCardApplicationRepository applicationRepository;
    private final CreditScoreRepository creditScoreRepository;
    private final CreditCardRepository creditCardRepository;
    private final AuditLogRepository auditLogRepository;
    private final CryptoService cryptoService;
    private final PasswordEncoder passwordEncoder;
    private final CardAllocationEngine allocationEngine;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public CreditCardWorkflowService(CustomerRepository customerRepository,
                                     EmploymentRepository employmentRepository,
                                     IdentityDocumentRepository identityDocumentRepository,
                                     CreditCardApplicationRepository applicationRepository,
                                     CreditScoreRepository creditScoreRepository,
                                     CreditCardRepository creditCardRepository,
                                     AuditLogRepository auditLogRepository,
                                     CryptoService cryptoService,
                                     PasswordEncoder passwordEncoder,
                                     CardAllocationEngine allocationEngine,
                                     KafkaTemplate<String, Object> kafkaTemplate) {
        this.customerRepository = customerRepository;
        this.employmentRepository = employmentRepository;
        this.identityDocumentRepository = identityDocumentRepository;
        this.applicationRepository = applicationRepository;
        this.creditScoreRepository = creditScoreRepository;
        this.creditCardRepository = creditCardRepository;
        this.auditLogRepository = auditLogRepository;
        this.cryptoService = cryptoService;
        this.passwordEncoder = passwordEncoder;
        this.allocationEngine = allocationEngine;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Transactional
    public ApplicationSubmitResponse submitApplication(CreateApplicationRequest req) {
        var c = req.customer();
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
                c.firstName(), c.lastName(), c.email(), c.phoneNumber(), c.dateOfBirth()));

        var e = req.employment();
        Employment employment = employmentRepository.save(new Employment(
                customer, e.employerName(), e.employmentType(), e.annualSalary(), e.currency()));

        var doc = req.identityDocument();
        String plainDocNumber = doc.documentNumber().trim().toUpperCase();
        identityDocumentRepository.save(new IdentityDocument(
                customer, doc.documentType(), cryptoService.encrypt(plainDocNumber)));

        String appNumber = "APP" + ThreadLocalRandom.current().nextInt(100000, 999999);
        CreditCardApplication app = applicationRepository.save(new CreditCardApplication(
                appNumber, customer, req.existingCreditCardCount()));

        auditLogRepository.save(new AuditLog(
                customer.getId(), null, "APPLICATION_SUBMITTED",
                "Submitted credit card application " + appNumber));

        CreditCheckRequestedEvent event = new CreditCheckRequestedEvent(
                app.getId(),
                app.getApplicationNumber(),
                customer.getId(),
                customer.getFirstName() + " " + customer.getLastName(),
                customer.getEmail(),
                doc.documentType().name(),
                plainDocNumber,
                employment.getAnnualSalary(),
                req.existingCreditCardCount(),
                Instant.now()
        );
        kafkaTemplate.send(KafkaTopics.CREDIT_CHECK_REQUESTS, app.getId().toString(), event);
        log.info("Published credit check request for application {}", app.getApplicationNumber());

        return new ApplicationSubmitResponse(
                app.getId(),
                app.getApplicationNumber(),
                customer.getId(),
                app.getStatus(),
                null,
                "Application submitted successfully; credit check in progress"
        );
    }

    @KafkaListener(topics = KafkaTopics.CREDIT_SCORE_RESULTS, groupId = "${spring.kafka.consumer.group-id}")
    @Transactional
    public void handleCreditScoreResult(CreditScoreResultEvent event) {
        log.info("Received credit score {} for application {}", event.creditScore(), event.applicationId());
        CreditCardApplication app = applicationRepository.findById(event.applicationId())
                .orElse(null);
        if (app == null) {
            log.warn("Application {} not found for credit score event", event.applicationId());
            return;
        }

        Customer customer = app.getCustomer();
        if (creditScoreRepository.findByApplicationId(app.getId()).isEmpty()) {
            creditScoreRepository.save(new CreditScore(customer, app, event.creditScore(), event.calculatedAt()));
        }

        Optional<CardAllocationEngine.AllocationDecision> decisionOpt = allocationEngine.decide(event.creditScore());
        if (decisionOpt.isEmpty()) {
            String reason = "Additional documents required for credit score " + event.creditScore();
            app.markAdditionalDocumentsRequired(reason);
            applicationRepository.save(app);
            auditLogRepository.save(new AuditLog(customer.getId(), null, "ADDITIONAL_DOCUMENTS_REQUIRED", reason));
            kafkaTemplate.send(KafkaTopics.NOTIFICATION_EVENTS, app.getId().toString(), new NotificationEvent(
                    app.getId(), customer.getId(), customer.getEmail(),
                    "ADDITIONAL_DOCUMENTS_REQUIRED",
                    "Z Bank Action Required - Additional Documents",
                    "Dear " + customer.getFirstName() + ", please provide additional documents for application " + app.getApplicationNumber() + ".",
                    Instant.now()
            ));
            return;
        }

        app.markApproved();
        applicationRepository.save(app);

        if (creditCardRepository.findByApplicationId(app.getId()).isEmpty()) {
            issueCardInternal(app, customer, decisionOpt.get());
        }
    }

    private CreditCard issueCardInternal(CreditCardApplication app, Customer customer,
                                         CardAllocationEngine.AllocationDecision decision) {
        String plainCardNumber = allocationEngine.generateCardNumber(decision.cardType());
        String firstTimePin = allocationEngine.generateFirstTimePin();

        CreditCard card = creditCardRepository.save(new CreditCard(
                app,
                customer,
                cryptoService.encrypt(plainCardNumber),
                cryptoService.sha256Hex(plainCardNumber),
                plainCardNumber.substring(plainCardNumber.length() - 4),
                decision.cardType(),
                decision.creditLimit(),
                passwordEncoder.encode(firstTimePin)
        ));

        auditLogRepository.save(new AuditLog(
                customer.getId(), card.getId(), "CARD_ALLOCATED",
                decision.cardType() + " card allocated with limit " + decision.creditLimit()));

        kafkaTemplate.send(KafkaTopics.NOTIFICATION_EVENTS, app.getId().toString(), new NotificationEvent(
                app.getId(), customer.getId(), customer.getEmail(),
                "CARD_ISSUED",
                "Z Bank Credit Card Approved & Allocated",
                String.format("CardType=%s|Limit=%s|CardNumber=%s|FirstTimePin=%s",
                        decision.cardType(), decision.creditLimit(), plainCardNumber, firstTimePin),
                Instant.now()
        ));
        return card;
    }

    @Transactional
    public ApplyCardResponse applyCard(ApplyCardRequest request) {
        CreditCardApplication app = applicationRepository.findById(request.applicationId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found"));

        if (app.getStatus() == ApplicationStatus.ADDITIONAL_DOCUMENTS_REQUIRED
                || app.getStatus() == ApplicationStatus.REJECTED) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Card cannot be allocated: " + app.getStatus());
        }
        if (app.getStatus() == ApplicationStatus.CREDIT_CHECK_IN_PROGRESS
                || app.getStatus() == ApplicationStatus.SUBMITTED) {
            throw new BusinessException(HttpStatus.CONFLICT, "Credit check is still in progress");
        }

        CreditCard card = creditCardRepository.findByApplicationId(app.getId())
                .orElseGet(() -> {
                    int score = creditScoreRepository.findByApplicationId(app.getId())
                            .map(CreditScore::getScore)
                            .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "Credit score not available"));
                    var decision = allocationEngine.decide(score)
                            .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "Score does not qualify for card allocation"));
                    return issueCardInternal(app, app.getCustomer(), decision);
                });

        app.markCardIssued();
        applicationRepository.save(app);

        return new ApplyCardResponse(
                app.getId(),
                app.getStatus(),
                new IssuedCardInfo(card.getId(), card.getMaskedCardNumber(), card.getCardType(), card.getCreditLimit(), card.getStatus()),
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

        CreditCard card = creditCardRepository.findByCardNumberHash(cryptoService.sha256Hex(req.cardNumber()))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Credit card not found"));

        if (card.getStatus() != CardStatus.PENDING_ACTIVATION) {
            throw new BusinessException(HttpStatus.CONFLICT, "Card is already activated or blocked");
        }
        if (!passwordEncoder.matches(req.firstTimePin(), card.getPinHash())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid first time PIN");
        }

        UUID customerId = card.getCustomer().getId();
        boolean documentMatches = identityDocumentRepository.findByCustomerId(customerId).stream()
                .map(doc -> cryptoService.decrypt(doc.getDocumentNumberEncrypt()))
                .anyMatch(plain -> plain.equalsIgnoreCase(req.documentId().trim()));

        if (!documentMatches) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Document ID does not match customer records");
        }

        card.activateWithNewPin(passwordEncoder.encode(req.newPin()));
        creditCardRepository.save(card);

        auditLogRepository.save(new AuditLog(
                customerId, card.getId(), "PIN_GENERATED",
                "Default PIN changed during first-time login and card activated"));

        kafkaTemplate.send(KafkaTopics.NOTIFICATION_EVENTS, card.getApplication().getId().toString(), new NotificationEvent(
                card.getApplication().getId(),
                customerId,
                card.getCustomer().getEmail(),
                "PIN_GENERATED",
                "Z Bank Card Activated - PIN Updated",
                "Your Z Bank credit card " + card.getMaskedCardNumber() + " has been activated with your new PIN.",
                Instant.now()
        ));

        return new FirstTimeLoginResponse(
                card.getId(),
                card.getMaskedCardNumber(),
                card.getStatus(),
                "PIN_GENERATED",
                "PIN updated and credit card activated successfully"
        );
    }

    @Transactional(readOnly = true)
    public ApplicationDetailsResponse getApplicationDetails(UUID appId) {
        CreditCardApplication app = applicationRepository.findById(appId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found"));
        Customer c = app.getCustomer();
        EmploymentSummary emp = employmentRepository.findByCustomerId(c.getId())
                .map(e -> new EmploymentSummary(e.getEmployerName(), e.getEmploymentType(), e.getAnnualSalary(), e.getCurrency()))
                .orElse(null);
        Integer score = creditScoreRepository.findByApplicationId(appId).map(CreditScore::getScore).orElse(null);
        CardSummary card = creditCardRepository.findByApplicationId(appId).map(this::toCardSummary).orElse(null);

        return new ApplicationDetailsResponse(
                app.getId(),
                app.getApplicationNumber(),
                app.getStatus(),
                app.getRejectionReason(),
                app.getSubmittedAt(),
                app.getProcessedAt(),
                new CustomerSummary(c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getPhoneNumber()),
                emp,
                score,
                card
        );
    }

    @Transactional(readOnly = true)
    public ApplicationStatusResponse getApplicationStatus(UUID appId) {
        CreditCardApplication app = applicationRepository.findById(appId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found"));
        Integer score = creditScoreRepository.findByApplicationId(appId).map(CreditScore::getScore).orElse(null);
        return new ApplicationStatusResponse(app.getId(), app.getApplicationNumber(), app.getStatus(), score, app.getRejectionReason());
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
        EmploymentSummary emp = employmentRepository.findByCustomerId(customerId)
                .map(e -> new EmploymentSummary(e.getEmployerName(), e.getEmploymentType(), e.getAnnualSalary(), e.getCurrency()))
                .orElse(null);
        IdentityDocumentMasked maskedDoc = identityDocumentRepository.findByCustomerId(customerId).stream()
                .findFirst()
                .map(d -> new IdentityDocumentMasked(
                        d.getDocumentType(),
                        cryptoService.maskLast4(cryptoService.decrypt(d.getDocumentNumberEncrypt()))))
                .orElse(null);

        return new CustomerDetailsResponse(
                c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getPhoneNumber(),
                c.getDateOfBirth(), emp, maskedDoc, c.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<AuditLog> getCustomerAuditLogs(UUID customerId) {
        return auditLogRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    private CardSummary toCardSummary(CreditCard card) {
        return new CardSummary(
                card.getId(),
                card.getMaskedCardNumber(),
                card.getCardType(),
                card.getCreditLimit(),
                card.getStatus(),
                card.getCreatedAt(),
                card.getActivatedAt()
        );
    }
}
