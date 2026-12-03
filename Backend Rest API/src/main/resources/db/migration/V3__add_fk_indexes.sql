CREATE INDEX IF NOT EXISTS idx_account_customer_id ON account (customer_id);
CREATE INDEX IF NOT EXISTS idx_transaction_account_id ON transaction (account_id);
