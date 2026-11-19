-- =====================================================================
--  LendLoop v2  -  Borrow. Return. Repeat.
--  Campus marketplace: rent, sell, lend for free and negotiate.
--  MySQL 8.0+ schema. database/lendloop.sql = this schema + generated
--  synthetic demo data (see DemoDataGenerator).
--
--  WARNING: this script DROPS an existing `lendloop` database first.
-- =====================================================================

DROP DATABASE IF EXISTS lendloop;
CREATE DATABASE lendloop CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE lendloop;

-- ---------------------------------------------------------------------
--  Reference data
-- ---------------------------------------------------------------------
CREATE TABLE departments (
    department_id  INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    code           VARCHAR(12)   NOT NULL,
    name           VARCHAR(120)  NOT NULL,
    is_academic    BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_departments PRIMARY KEY (department_id),
    CONSTRAINT uq_departments_code UNIQUE (code),
    CONSTRAINT uq_departments_name UNIQUE (name)
) ENGINE = InnoDB;

CREATE TABLE campus_locations (
    location_id  INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    name         VARCHAR(80)   NOT NULL,
    zone         ENUM('HOSTEL','ACADEMIC','COMMON') NOT NULL,
    sort_order   SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    CONSTRAINT pk_campus_locations PRIMARY KEY (location_id),
    CONSTRAINT uq_campus_locations_name UNIQUE (name)
) ENGINE = InnoDB;

CREATE TABLE categories (
    category_id  INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    name         VARCHAR(50)   NOT NULL,
    description  VARCHAR(200)  NULL,
    icon_key     VARCHAR(40)   NOT NULL,
    color_hex    CHAR(7)       NOT NULL,
    sort_order   TINYINT UNSIGNED NOT NULL DEFAULT 0,
    CONSTRAINT pk_categories PRIMARY KEY (category_id),
    CONSTRAINT uq_categories_name UNIQUE (name),
    CONSTRAINT chk_categories_color CHECK (color_hex REGEXP '^#[0-9A-Fa-f]{6}$')
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Accounts, verification and trust
-- ---------------------------------------------------------------------
CREATE TABLE users (
    user_id                   INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    roll_number               VARCHAR(20)   NULL,                 -- unique student identifier (NULL for staff)
    full_name                 VARCHAR(100)  NOT NULL,
    email                     VARCHAR(150)  NOT NULL,
    password_hash             VARCHAR(255)  NOT NULL,             -- PBKDF2-HMAC-SHA512
    phone                     VARCHAR(20)   NULL,
    department_id             INT UNSIGNED  NULL,
    year_of_study             TINYINT UNSIGNED NULL,
    hostel_location_id        INT UNSIGNED  NULL,
    bio                       VARCHAR(300)  NULL,
    avatar_path               VARCHAR(255)  NULL,
    role                      ENUM('STUDENT','ADMIN') NOT NULL DEFAULT 'STUDENT',
    status                    ENUM('ACTIVE','SUSPENDED') NOT NULL DEFAULT 'ACTIVE',
    trust_category            ENUM('TRUSTED','NORMAL','FLAGGED','UNDER_INVESTIGATION','CONFIRMED_VIOLATION') NOT NULL DEFAULT 'NORMAL',
    email_verified            BOOLEAN       NOT NULL DEFAULT FALSE,
    listing_restricted_until  DATETIME      NULL,                 -- temporary restriction set by an admin
    trading_restricted_until  DATETIME      NULL,
    is_demo                   BOOLEAN       NOT NULL DEFAULT FALSE, -- synthetic demonstration account
    created_at                DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login_at             DATETIME      NULL,
    CONSTRAINT pk_users PRIMARY KEY (user_id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT uq_users_roll UNIQUE (roll_number),
    CONSTRAINT fk_users_department FOREIGN KEY (department_id) REFERENCES departments (department_id),
    CONSTRAINT fk_users_hostel FOREIGN KEY (hostel_location_id) REFERENCES campus_locations (location_id),
    CONSTRAINT chk_users_year CHECK (year_of_study IS NULL OR year_of_study BETWEEN 1 AND 6),
    CONSTRAINT chk_users_student_roll CHECK (role = 'ADMIN' OR roll_number IS NOT NULL),
    INDEX idx_users_phone (phone)
) ENGINE = InnoDB;

-- One row per student: e-mail OTP state and the verification decision
CREATE TABLE student_verification (
    verification_id  INT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id          INT UNSIGNED NOT NULL,
    status           ENUM('PENDING','VERIFIED','REJECTED') NOT NULL DEFAULT 'PENDING',
    method           ENUM('EMAIL_OTP','ADMIN_MANUAL') NULL,
    otp_hash         CHAR(64)     NULL,                           -- SHA-256 of salt + code, never the code
    otp_salt         CHAR(32)     NULL,
    otp_expires_at   DATETIME     NULL,
    otp_attempts     TINYINT UNSIGNED NOT NULL DEFAULT 0,
    otp_sent_at      DATETIME     NULL,
    verified_at      DATETIME     NULL,
    reviewed_by      INT UNSIGNED NULL,
    notes            VARCHAR(300) NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_student_verification PRIMARY KEY (verification_id),
    CONSTRAINT uq_verification_user UNIQUE (user_id),
    CONSTRAINT fk_verification_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_verification_admin FOREIGN KEY (reviewed_by) REFERENCES users (user_id)
) ENGINE = InnoDB;

-- E-mails sent by the app. In demo mode messages are only stored here (no real e-mail).
CREATE TABLE email_outbox (
    email_id    INT UNSIGNED NOT NULL AUTO_INCREMENT,
    to_address  VARCHAR(150) NOT NULL,
    subject     VARCHAR(150) NOT NULL,
    body        TEXT         NOT NULL,
    channel     ENUM('DEMO_OUTBOX','SMTP') NOT NULL,
    status      ENUM('SENT','FAILED') NOT NULL,
    error       VARCHAR(300) NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_email_outbox PRIMARY KEY (email_id),
    INDEX idx_outbox_to (to_address, created_at)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Listings (each row of `items` is one listing: what is offered and on which terms)
-- ---------------------------------------------------------------------
CREATE TABLE items (
    item_id             INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    owner_id            INT UNSIGNED  NOT NULL,
    category_id         INT UNSIGNED  NOT NULL,
    title               VARCHAR(120)  NOT NULL,
    description         TEXT          NOT NULL,
    item_condition      ENUM('NEW','LIKE_NEW','GOOD','FAIR') NOT NULL DEFAULT 'GOOD',
    listing_type        ENUM('FREE','RENT','SALE') NOT NULL,
    sale_price          DECIMAL(10,2) NULL,
    rent_daily          DECIMAL(10,2) NULL,
    rent_weekly         DECIMAL(10,2) NULL,
    security_deposit    DECIMAL(10,2) NOT NULL DEFAULT 0,
    late_fee_daily      DECIMAL(10,2) NOT NULL DEFAULT 0,
    min_days            TINYINT UNSIGNED NOT NULL DEFAULT 1,
    max_days            TINYINT UNSIGNED NOT NULL DEFAULT 7,
    negotiable          BOOLEAN       NOT NULL DEFAULT TRUE,
    pickup_location_id  INT UNSIGNED  NULL,
    pickup_note         VARCHAR(120)  NULL,
    borrowing_terms     VARCHAR(500)  NULL,
    image_path          VARCHAR(255)  NULL,
    status              ENUM('AVAILABLE','PAUSED','RESERVED','SOLD','EXPIRED','DELETED','REMOVED') NOT NULL DEFAULT 'AVAILABLE',
    removed_reason      VARCHAR(255)  NULL,
    expires_at          DATETIME      NULL,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_items PRIMARY KEY (item_id),
    CONSTRAINT fk_items_owner FOREIGN KEY (owner_id) REFERENCES users (user_id),
    CONSTRAINT fk_items_category FOREIGN KEY (category_id) REFERENCES categories (category_id),
    CONSTRAINT fk_items_location FOREIGN KEY (pickup_location_id) REFERENCES campus_locations (location_id),
    CONSTRAINT chk_items_sale_price CHECK (listing_type <> 'SALE' OR (sale_price IS NOT NULL AND sale_price > 0)),
    CONSTRAINT chk_items_rent_price CHECK (listing_type <> 'RENT' OR (rent_daily IS NOT NULL AND rent_daily > 0)),
    CONSTRAINT chk_items_money CHECK (security_deposit >= 0 AND late_fee_daily >= 0 AND (rent_weekly IS NULL OR rent_weekly > 0)),
    CONSTRAINT chk_items_days CHECK (min_days >= 1 AND max_days <= 60 AND min_days <= max_days),
    INDEX idx_items_browse (status, listing_type, category_id),
    INDEX idx_items_owner (owner_id)
) ENGINE = InnoDB;

-- Dates the owner blocks (e.g. "I need it during exams")
CREATE TABLE item_availability (
    block_id    INT UNSIGNED NOT NULL AUTO_INCREMENT,
    item_id     INT UNSIGNED NOT NULL,
    start_date  DATE         NOT NULL,
    end_date    DATE         NOT NULL,
    reason      VARCHAR(120) NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_item_availability PRIMARY KEY (block_id),
    CONSTRAINT fk_availability_item FOREIGN KEY (item_id) REFERENCES items (item_id) ON DELETE CASCADE,
    CONSTRAINT chk_availability_dates CHECK (end_date >= start_date),
    INDEX idx_availability_item (item_id, start_date, end_date)
) ENGINE = InnoDB;

CREATE TABLE wishlists (
    user_id     INT UNSIGNED NOT NULL,
    item_id     INT UNSIGNED NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_wishlists PRIMARY KEY (user_id, item_id),
    CONSTRAINT fk_wishlists_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_wishlists_item FOREIGN KEY (item_id) REFERENCES items (item_id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- Browsing events: recently viewed, trending and recommendations
CREATE TABLE item_views (
    view_id    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id    INT UNSIGNED    NOT NULL,
    item_id    INT UNSIGNED    NOT NULL,
    viewed_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_item_views PRIMARY KEY (view_id),
    CONSTRAINT fk_views_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_views_item FOREIGN KEY (item_id) REFERENCES items (item_id) ON DELETE CASCADE,
    INDEX idx_views_user (user_id, viewed_at),
    INDEX idx_views_item (item_id, viewed_at)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Negotiation: one conversation per interested student and listing.
--  Messages and offers (offer -> counter-offer -> ...) both belong to it.
-- ---------------------------------------------------------------------
CREATE TABLE negotiations (
    negotiation_id    INT UNSIGNED NOT NULL AUTO_INCREMENT,
    item_id           INT UNSIGNED NOT NULL,
    buyer_id          INT UNSIGNED NOT NULL,                     -- buyer, renter or borrower
    status            ENUM('OPEN','AGREED','CLOSED') NOT NULL DEFAULT 'OPEN',
    last_activity_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_negotiations PRIMARY KEY (negotiation_id),
    CONSTRAINT uq_negotiations_thread UNIQUE (item_id, buyer_id),
    CONSTRAINT fk_negotiations_item FOREIGN KEY (item_id) REFERENCES items (item_id),
    CONSTRAINT fk_negotiations_buyer FOREIGN KEY (buyer_id) REFERENCES users (user_id),
    INDEX idx_negotiations_buyer (buyer_id, last_activity_at)
) ENGINE = InnoDB;

CREATE TABLE offers (
    offer_id         INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    negotiation_id   INT UNSIGNED  NOT NULL,
    made_by          INT UNSIGNED  NOT NULL,
    amount           DECIMAL(10,2) NOT NULL,                     -- SALE: price, RENT: total rent for the dates, FREE: 0
    start_date       DATE          NULL,                         -- RENT / FREE booking dates
    end_date         DATE          NULL,
    message          VARCHAR(300)  NULL,
    status           ENUM('PENDING','ACCEPTED','REJECTED','COUNTERED','WITHDRAWN','EXPIRED','CANCELLED') NOT NULL DEFAULT 'PENDING',
    parent_offer_id  INT UNSIGNED  NULL,                         -- the offer this one counters
    expires_at       DATETIME      NOT NULL,
    responded_at     DATETIME      NULL,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_offers PRIMARY KEY (offer_id),
    CONSTRAINT fk_offers_negotiation FOREIGN KEY (negotiation_id) REFERENCES negotiations (negotiation_id),
    CONSTRAINT fk_offers_user FOREIGN KEY (made_by) REFERENCES users (user_id),
    CONSTRAINT fk_offers_parent FOREIGN KEY (parent_offer_id) REFERENCES offers (offer_id),
    CONSTRAINT chk_offers_amount CHECK (amount >= 0),
    CONSTRAINT chk_offers_dates CHECK (start_date IS NULL OR (end_date IS NOT NULL AND end_date >= start_date)),
    INDEX idx_offers_negotiation (negotiation_id, status),
    INDEX idx_offers_expiry (status, expires_at)
) ENGINE = InnoDB;

CREATE TABLE messages (
    message_id      INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    negotiation_id  INT UNSIGNED  NOT NULL,
    sender_id       INT UNSIGNED  NOT NULL,
    body            VARCHAR(1000) NOT NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at         DATETIME      NULL,
    CONSTRAINT pk_messages PRIMARY KEY (message_id),
    CONSTRAINT fk_messages_negotiation FOREIGN KEY (negotiation_id) REFERENCES negotiations (negotiation_id),
    CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users (user_id),
    INDEX idx_messages_thread (negotiation_id, created_at)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Deals
-- ---------------------------------------------------------------------
-- Free loans and paid rentals: pickup, return, deposit and late fees
CREATE TABLE rental_transactions (
    rental_id            INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    item_id              INT UNSIGNED  NOT NULL,
    renter_id            INT UNSIGNED  NOT NULL,
    negotiation_id       INT UNSIGNED  NULL,
    offer_id             INT UNSIGNED  NULL,                     -- the accepted offer
    kind                 ENUM('FREE','RENT') NOT NULL,
    start_date           DATE          NOT NULL,
    end_date             DATE          NOT NULL,
    rental_charge        DECIMAL(10,2) NOT NULL DEFAULT 0,        -- agreed rent for the whole period
    security_deposit     DECIMAL(10,2) NOT NULL DEFAULT 0,
    late_fee_daily       DECIMAL(10,2) NOT NULL DEFAULT 0,
    late_fee_charged     DECIMAL(10,2) NOT NULL DEFAULT 0,
    deposit_deduction    DECIMAL(10,2) NOT NULL DEFAULT 0,
    deduction_reason     VARCHAR(300)  NULL,
    deposit_status       ENUM('NONE','PENDING','HELD','REFUNDED','PARTIALLY_REFUNDED','FORFEITED','DISPUTED') NOT NULL DEFAULT 'NONE',
    status               ENUM('AWAITING_PICKUP','ACTIVE','RETURNED','CANCELLED') NOT NULL DEFAULT 'AWAITING_PICKUP',
    picked_up_at         DATETIME      NULL,
    returned_at          DATETIME      NULL,
    return_note          VARCHAR(300)  NULL,
    cancelled_by         INT UNSIGNED  NULL,
    cancel_reason        VARCHAR(300)  NULL,
    reminder_sent_at     DATETIME      NULL,
    overdue_notified_at  DATETIME      NULL,
    created_at           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_rental_transactions PRIMARY KEY (rental_id),
    CONSTRAINT uq_rentals_offer UNIQUE (offer_id),
    CONSTRAINT fk_rentals_item FOREIGN KEY (item_id) REFERENCES items (item_id),
    CONSTRAINT fk_rentals_renter FOREIGN KEY (renter_id) REFERENCES users (user_id),
    CONSTRAINT fk_rentals_negotiation FOREIGN KEY (negotiation_id) REFERENCES negotiations (negotiation_id),
    CONSTRAINT fk_rentals_offer FOREIGN KEY (offer_id) REFERENCES offers (offer_id),
    CONSTRAINT fk_rentals_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users (user_id),
    CONSTRAINT chk_rentals_dates CHECK (end_date >= start_date),
    CONSTRAINT chk_rentals_timeline CHECK (returned_at IS NULL OR (picked_up_at IS NOT NULL AND returned_at >= picked_up_at)),
    CONSTRAINT chk_rentals_money CHECK (rental_charge >= 0 AND security_deposit >= 0 AND late_fee_charged >= 0 AND deposit_deduction >= 0),
    CONSTRAINT chk_rentals_free CHECK (kind = 'RENT' OR rental_charge = 0),
    INDEX idx_rentals_item (item_id, status, start_date, end_date),
    INDEX idx_rentals_renter (renter_id, status)
) ENGINE = InnoDB;

CREATE TABLE sale_transactions (
    sale_id          INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    item_id          INT UNSIGNED  NOT NULL,
    buyer_id         INT UNSIGNED  NOT NULL,
    negotiation_id   INT UNSIGNED  NULL,
    offer_id         INT UNSIGNED  NULL,
    listed_price     DECIMAL(10,2) NOT NULL,
    agreed_price     DECIMAL(10,2) NOT NULL,
    status           ENUM('AWAITING_HANDOFF','COMPLETED','CANCELLED') NOT NULL DEFAULT 'AWAITING_HANDOFF',
    handed_over_at   DATETIME      NULL,
    cancelled_by     INT UNSIGNED  NULL,
    cancel_reason    VARCHAR(300)  NULL,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- At most one non-cancelled sale per item: a database-level guard against two accepted offers
    open_sale_guard  INT UNSIGNED GENERATED ALWAYS AS (CASE WHEN status <> 'CANCELLED' THEN item_id END) STORED,
    CONSTRAINT pk_sale_transactions PRIMARY KEY (sale_id),
    CONSTRAINT uq_sales_offer UNIQUE (offer_id),
    CONSTRAINT uq_sales_one_per_item UNIQUE (open_sale_guard),
    CONSTRAINT fk_sales_item FOREIGN KEY (item_id) REFERENCES items (item_id),
    CONSTRAINT fk_sales_buyer FOREIGN KEY (buyer_id) REFERENCES users (user_id),
    CONSTRAINT fk_sales_negotiation FOREIGN KEY (negotiation_id) REFERENCES negotiations (negotiation_id),
    CONSTRAINT fk_sales_offer FOREIGN KEY (offer_id) REFERENCES offers (offer_id),
    CONSTRAINT fk_sales_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users (user_id),
    CONSTRAINT chk_sales_price CHECK (agreed_price > 0 AND listed_price > 0),
    INDEX idx_sales_buyer (buyer_id, status)
) ENGINE = InnoDB;

-- Simulated payments: no real money moves; every payment gets a receipt number once paid
CREATE TABLE payments (
    payment_id   INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    receipt_no   VARCHAR(24)   NULL,
    rental_id    INT UNSIGNED  NULL,
    sale_id      INT UNSIGNED  NULL,
    payer_id     INT UNSIGNED  NOT NULL,
    payee_id     INT UNSIGNED  NOT NULL,
    purpose      ENUM('SALE_PRICE','RENTAL_FEE','SECURITY_DEPOSIT','LATE_FEE','DAMAGE_CHARGE','DEPOSIT_REFUND') NOT NULL,
    amount       DECIMAL(10,2) NOT NULL,
    method       ENUM('SIMULATED_UPI','CASH','DEPOSIT_ADJUSTMENT') NULL,
    status       ENUM('PENDING','PAID','REFUNDED','DISPUTED','CANCELLED') NOT NULL DEFAULT 'PENDING',
    reference    VARCHAR(40)   NULL,
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at      DATETIME      NULL,
    updated_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_payments PRIMARY KEY (payment_id),
    CONSTRAINT uq_payments_receipt UNIQUE (receipt_no),
    CONSTRAINT fk_payments_rental FOREIGN KEY (rental_id) REFERENCES rental_transactions (rental_id),
    CONSTRAINT fk_payments_sale FOREIGN KEY (sale_id) REFERENCES sale_transactions (sale_id),
    CONSTRAINT fk_payments_payer FOREIGN KEY (payer_id) REFERENCES users (user_id),
    CONSTRAINT fk_payments_payee FOREIGN KEY (payee_id) REFERENCES users (user_id),
    CONSTRAINT chk_payments_amount CHECK (amount > 0),
    CONSTRAINT chk_payments_one_deal CHECK ((rental_id IS NULL) <> (sale_id IS NULL)),
    CONSTRAINT chk_payments_parties CHECK (payer_id <> payee_id),
    INDEX idx_payments_payer (payer_id, status),
    INDEX idx_payments_payee (payee_id, status)
) ENGINE = InnoDB;

-- Single-use handoff codes: PICKUP / RETURN for rentals, HANDOFF for sales
CREATE TABLE qr_verifications (
    qr_id        INT UNSIGNED NOT NULL AUTO_INCREMENT,
    rental_id    INT UNSIGNED NULL,
    sale_id      INT UNSIGNED NULL,
    purpose      ENUM('PICKUP','RETURN','HANDOFF') NOT NULL,
    token        CHAR(12)     NOT NULL,
    status       ENUM('PENDING','VERIFIED','REVOKED') NOT NULL DEFAULT 'PENDING',
    generated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_at  DATETIME     NULL,
    verified_by  INT UNSIGNED NULL,
    CONSTRAINT pk_qr_verifications PRIMARY KEY (qr_id),
    CONSTRAINT uq_qr_token UNIQUE (token),
    CONSTRAINT uq_qr_rental_purpose UNIQUE (rental_id, purpose),
    CONSTRAINT uq_qr_sale_purpose UNIQUE (sale_id, purpose),
    CONSTRAINT fk_qr_rental FOREIGN KEY (rental_id) REFERENCES rental_transactions (rental_id),
    CONSTRAINT fk_qr_sale FOREIGN KEY (sale_id) REFERENCES sale_transactions (sale_id),
    CONSTRAINT fk_qr_verifier FOREIGN KEY (verified_by) REFERENCES users (user_id),
    CONSTRAINT chk_qr_one_deal CHECK ((rental_id IS NULL) <> (sale_id IS NULL))
) ENGINE = InnoDB;

CREATE TABLE reviews (
    review_id      INT UNSIGNED NOT NULL AUTO_INCREMENT,
    rental_id      INT UNSIGNED NULL,
    sale_id        INT UNSIGNED NULL,
    reviewer_id    INT UNSIGNED NOT NULL,
    reviewee_id    INT UNSIGNED NOT NULL,
    reviewee_role  ENUM('LENDER','BORROWER','SELLER','BUYER') NOT NULL,
    rating         TINYINT UNSIGNED NOT NULL,
    comment        VARCHAR(500) NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_reviews PRIMARY KEY (review_id),
    CONSTRAINT uq_reviews_rental UNIQUE (rental_id, reviewer_id),
    CONSTRAINT uq_reviews_sale UNIQUE (sale_id, reviewer_id),
    CONSTRAINT fk_reviews_rental FOREIGN KEY (rental_id) REFERENCES rental_transactions (rental_id),
    CONSTRAINT fk_reviews_sale FOREIGN KEY (sale_id) REFERENCES sale_transactions (sale_id),
    CONSTRAINT fk_reviews_reviewer FOREIGN KEY (reviewer_id) REFERENCES users (user_id),
    CONSTRAINT fk_reviews_reviewee FOREIGN KEY (reviewee_id) REFERENCES users (user_id),
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT chk_reviews_not_self CHECK (reviewer_id <> reviewee_id),
    CONSTRAINT chk_reviews_one_deal CHECK ((rental_id IS NULL) <> (sale_id IS NULL)),
    INDEX idx_reviews_reviewee (reviewee_id)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Complaints, disputes and evidence
-- ---------------------------------------------------------------------
CREATE TABLE complaints (
    complaint_id       INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    complainant_id     INT UNSIGNED  NOT NULL,
    reported_user_id   INT UNSIGNED  NULL,
    item_id            INT UNSIGNED  NULL,
    rental_id          INT UNSIGNED  NULL,
    sale_id            INT UNSIGNED  NULL,
    negotiation_id     INT UNSIGNED  NULL,
    category           ENUM('FAKE_LISTING','MISLEADING_DESCRIPTION','NON_RETURN','DAMAGED_ITEM','PAYMENT_DISPUTE',
                            'FRAUDULENT_ACCOUNT','HARASSMENT','OTHER') NOT NULL,
    description        VARCHAR(2000) NOT NULL,
    status             ENUM('OPEN','UNDER_REVIEW','AWAITING_INFO','RESOLVED','DISMISSED') NOT NULL DEFAULT 'OPEN',
    priority           ENUM('LOW','MEDIUM','HIGH') NOT NULL DEFAULT 'MEDIUM',
    outcome            ENUM('UPHELD','NOT_UPHELD') NULL,
    resolution_notes   VARCHAR(1000) NULL,
    assigned_admin_id  INT UNSIGNED  NULL,
    created_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    resolved_at        DATETIME      NULL,
    CONSTRAINT pk_complaints PRIMARY KEY (complaint_id),
    CONSTRAINT fk_complaints_complainant FOREIGN KEY (complainant_id) REFERENCES users (user_id),
    CONSTRAINT fk_complaints_reported FOREIGN KEY (reported_user_id) REFERENCES users (user_id),
    CONSTRAINT fk_complaints_item FOREIGN KEY (item_id) REFERENCES items (item_id),
    CONSTRAINT fk_complaints_rental FOREIGN KEY (rental_id) REFERENCES rental_transactions (rental_id),
    CONSTRAINT fk_complaints_sale FOREIGN KEY (sale_id) REFERENCES sale_transactions (sale_id),
    CONSTRAINT fk_complaints_negotiation FOREIGN KEY (negotiation_id) REFERENCES negotiations (negotiation_id),
    CONSTRAINT fk_complaints_admin FOREIGN KEY (assigned_admin_id) REFERENCES users (user_id),
    CONSTRAINT chk_complaints_target CHECK (reported_user_id IS NOT NULL OR item_id IS NOT NULL),
    INDEX idx_complaints_status (status, priority),
    INDEX idx_complaints_reported (reported_user_id)
) ENGINE = InnoDB;

CREATE TABLE dispute_evidence (
    evidence_id   INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    complaint_id  INT UNSIGNED  NOT NULL,
    uploaded_by   INT UNSIGNED  NOT NULL,
    file_path     VARCHAR(255)  NULL,                            -- photo / screenshot
    statement     VARCHAR(1000) NULL,                            -- written statement from either party
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_dispute_evidence PRIMARY KEY (evidence_id),
    CONSTRAINT fk_evidence_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (complaint_id) ON DELETE CASCADE,
    CONSTRAINT fk_evidence_user FOREIGN KEY (uploaded_by) REFERENCES users (user_id),
    CONSTRAINT chk_evidence_content CHECK (file_path IS NOT NULL OR statement IS NOT NULL)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Notifications
-- ---------------------------------------------------------------------
CREATE TABLE notifications (
    notification_id  INT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id          INT UNSIGNED NOT NULL,
    type             ENUM('OFFER_RECEIVED','OFFER_COUNTERED','OFFER_ACCEPTED','OFFER_REJECTED','OFFER_EXPIRED','OFFER_WITHDRAWN',
                          'BOOKING_CANCELLED','PAYMENT_DUE','PAYMENT_RECEIVED','PICKUP_CONFIRMED','RETURN_REMINDER','OVERDUE',
                          'RETURN_CONFIRMED','DEPOSIT_SETTLED','SALE_COMPLETED','REVIEW_RECEIVED','PRICE_DROP','LISTING_EXPIRED',
                          'LISTING_REMOVED','VERIFICATION','ACCOUNT','COMPLAINT_UPDATE','SYSTEM') NOT NULL,
    title            VARCHAR(120) NOT NULL,
    message          VARCHAR(400) NOT NULL,
    item_id          INT UNSIGNED NULL,
    negotiation_id   INT UNSIGNED NULL,
    rental_id        INT UNSIGNED NULL,
    sale_id          INT UNSIGNED NULL,
    complaint_id     INT UNSIGNED NULL,
    is_read          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_notifications PRIMARY KEY (notification_id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_item FOREIGN KEY (item_id) REFERENCES items (item_id) ON DELETE SET NULL,
    CONSTRAINT fk_notifications_negotiation FOREIGN KEY (negotiation_id) REFERENCES negotiations (negotiation_id) ON DELETE SET NULL,
    CONSTRAINT fk_notifications_rental FOREIGN KEY (rental_id) REFERENCES rental_transactions (rental_id) ON DELETE SET NULL,
    CONSTRAINT fk_notifications_sale FOREIGN KEY (sale_id) REFERENCES sale_transactions (sale_id) ON DELETE SET NULL,
    CONSTRAINT fk_notifications_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (complaint_id) ON DELETE SET NULL,
    INDEX idx_notifications_user (user_id, is_read, created_at)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
--  Trust & Safety
-- ---------------------------------------------------------------------
-- Explainable risk indicators. They prioritise human review; they are never a verdict.
CREATE TABLE risk_flags (
    flag_id           INT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id           INT UNSIGNED NOT NULL,
    indicator         ENUM('MULTIPLE_COMPLAINTS','FAILED_TRANSACTIONS','EXCESSIVE_CANCELLATIONS','DUPLICATE_LISTINGS',
                           'NON_RETURNS','RATING_MANIPULATION','SHARED_REGISTRATION_DETAILS','MISLEADING_LISTINGS') NOT NULL,
    severity          ENUM('LOW','MEDIUM','HIGH') NOT NULL,
    points            TINYINT UNSIGNED NOT NULL,
    evidence          VARCHAR(500) NOT NULL,
    status            ENUM('OPEN','REVIEWED','DISMISSED','CLEARED') NOT NULL DEFAULT 'OPEN',
    first_detected_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_detected_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by       INT UNSIGNED NULL,
    reviewed_at       DATETIME     NULL,
    CONSTRAINT pk_risk_flags PRIMARY KEY (flag_id),
    CONSTRAINT uq_risk_flags_indicator UNIQUE (user_id, indicator),
    CONSTRAINT fk_risk_flags_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_risk_flags_admin FOREIGN KEY (reviewed_by) REFERENCES users (user_id),
    CONSTRAINT chk_risk_flags_points CHECK (points <= 100)
) ENGINE = InnoDB;

-- Append-only audit log of every administrative decision
CREATE TABLE admin_actions (
    action_id       INT UNSIGNED NOT NULL AUTO_INCREMENT,
    admin_id        INT UNSIGNED NOT NULL,
    target_user_id  INT UNSIGNED NULL,
    item_id         INT UNSIGNED NULL,
    complaint_id    INT UNSIGNED NULL,
    action          ENUM('VERIFY_STUDENT','REJECT_VERIFICATION','MARK_TRUSTED','FLAG_ACCOUNT','OPEN_INVESTIGATION','WARN',
                         'RESTRICT_LISTINGS','RESTRICT_TRADING','SUSPEND','RESTORE','CONFIRM_VIOLATION','DISMISS_FLAG',
                         'START_CASE_REVIEW','REQUEST_INFO','RESOLVE_COMPLAINT','DISMISS_COMPLAINT','REMOVE_LISTING',
                         'RESTORE_LISTING','CHANGE_ROLE') NOT NULL,
    reason          VARCHAR(500) NOT NULL,
    details         VARCHAR(500) NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_admin_actions PRIMARY KEY (action_id),
    CONSTRAINT fk_admin_actions_admin FOREIGN KEY (admin_id) REFERENCES users (user_id),
    CONSTRAINT fk_admin_actions_user FOREIGN KEY (target_user_id) REFERENCES users (user_id),
    CONSTRAINT fk_admin_actions_item FOREIGN KEY (item_id) REFERENCES items (item_id),
    CONSTRAINT fk_admin_actions_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (complaint_id),
    INDEX idx_admin_actions_user (target_user_id, created_at)
) ENGINE = InnoDB;

-- The application only ever INSERTs into admin_actions (AdminActionDao has no update/delete).
-- database/audit_triggers.sql adds database-level enforcement; run it as root (triggers need
-- extra privileges when binary logging is enabled).

-- ---------------------------------------------------------------------
--  Reporting views
-- ---------------------------------------------------------------------
CREATE VIEW v_user_reputation AS
SELECT u.user_id,
       ROUND(AVG(r.rating), 2)                                                          AS avg_rating,
       COUNT(r.review_id)                                                               AS review_count,
       ROUND(AVG(CASE WHEN r.reviewee_role IN ('LENDER','SELLER')  THEN r.rating END), 2) AS owner_rating,
       ROUND(AVG(CASE WHEN r.reviewee_role IN ('BORROWER','BUYER') THEN r.rating END), 2) AS customer_rating
FROM users u
LEFT JOIN reviews r ON r.reviewee_id = u.user_id
GROUP BY u.user_id;

CREATE VIEW v_rental_details AS
SELECT t.rental_id, t.item_id, t.renter_id, t.negotiation_id, t.offer_id, t.kind, t.start_date, t.end_date,
       t.rental_charge, t.security_deposit, t.late_fee_daily, t.late_fee_charged, t.deposit_deduction, t.deduction_reason,
       t.deposit_status, t.status, t.picked_up_at, t.returned_at, t.return_note, t.cancelled_by, t.cancel_reason,
       t.created_at,
       i.title AS item_title, i.image_path, i.status AS item_status, i.owner_id,
       c.name AS category_name, c.color_hex, c.icon_key,
       o.full_name AS owner_name, o.avatar_path AS owner_avatar,
       r.full_name AS renter_name, r.avatar_path AS renter_avatar,
       (t.status = 'ACTIVE' AND t.end_date < CURDATE()) AS is_overdue
FROM rental_transactions t
JOIN items i      ON i.item_id = t.item_id
JOIN categories c ON c.category_id = i.category_id
JOIN users o      ON o.user_id = i.owner_id
JOIN users r      ON r.user_id = t.renter_id;

CREATE VIEW v_sale_details AS
SELECT s.sale_id, s.item_id, s.buyer_id, s.negotiation_id, s.offer_id, s.listed_price, s.agreed_price, s.status,
       s.handed_over_at, s.cancelled_by, s.cancel_reason, s.created_at,
       i.title AS item_title, i.image_path, i.status AS item_status, i.owner_id AS seller_id,
       c.name AS category_name, c.color_hex, c.icon_key,
       se.full_name AS seller_name, se.avatar_path AS seller_avatar,
       b.full_name AS buyer_name, b.avatar_path AS buyer_avatar
FROM sale_transactions s
JOIN items i      ON i.item_id = s.item_id
JOIN categories c ON c.category_id = i.category_id
JOIN users se     ON se.user_id = i.owner_id
JOIN users b      ON b.user_id = s.buyer_id;
