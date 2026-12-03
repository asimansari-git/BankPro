-- Initial BankPro PostgreSQL schema baseline (V1)
CREATE SEQUENCE IF NOT EXISTS customer_seq START WITH 1001 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS account_sequence START WITH 1001 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS debit_card_seq START WITH 12345 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS transaction_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS application_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE IF NOT EXISTS users_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE IF NOT EXISTS staff_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE IF NOT EXISTS customer (
    customerid BIGINT PRIMARY KEY DEFAULT nextval('customer_seq'),
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    dob DATE,
    address TEXT,
    contact_number VARCHAR(15),
    email VARCHAR(255) UNIQUE,
    password VARCHAR(255),
    image BYTEA,
    created_at TIMESTAMP WITH TIME ZONE,
    last_modified_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(255),
    last_modified_by VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS debit_card (
    card_number BIGINT PRIMARY KEY DEFAULT nextval('debit_card_seq'),
    cvv VARCHAR(3),
    card_holder_name VARCHAR(255),
    expiration_date DATE,
    pin VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS account (
    account_number BIGINT PRIMARY KEY DEFAULT nextval('account_sequence'),
    customer_id BIGINT REFERENCES customer(customerid),
    balance NUMERIC(19, 4),
    open_date TIMESTAMP WITH TIME ZONE,
    last_update_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(10),
    type VARCHAR(10),
    card_id BIGINT UNIQUE REFERENCES debit_card(card_number),
    version BIGINT DEFAULT 0,
    CONSTRAINT uq_account_customer_type UNIQUE (customer_id, type)
);

CREATE TABLE IF NOT EXISTS transaction (
    transaction_id BIGINT PRIMARY KEY DEFAULT nextval('transaction_seq'),
    account_id BIGINT NOT NULL REFERENCES account(account_number),
    amount NUMERIC(19, 4),
    balance_left NUMERIC(19, 4),
    transaction_date TIMESTAMP WITH TIME ZONE,
    description VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY DEFAULT nextval('users_seq'),
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255),
    roles VARCHAR(255)[]
);

CREATE TABLE IF NOT EXISTS staff (
    staff_id BIGINT PRIMARY KEY DEFAULT nextval('staff_seq'),
    first_name VARCHAR(255),
    last_name VARCHAR(255),
    email VARCHAR(255) UNIQUE,
    phone_number VARCHAR(255),
    address VARCHAR(255),
    password VARCHAR(255),
    roles VARCHAR(255)[]
);

CREATE TABLE IF NOT EXISTS application (
    id BIGINT PRIMARY KEY DEFAULT nextval('application_seq'),
    first_name VARCHAR(255),
    last_name VARCHAR(255),
    email VARCHAR(255),
    mobile_number VARCHAR(255),
    gender VARCHAR(255),
    dob DATE,
    address VARCHAR(255),
    password VARCHAR(255),
    image OID,
    verification_id OID,
    signature_image OID,
    status VARCHAR(255)
);
