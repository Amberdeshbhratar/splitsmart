-- Accounts that already exist keep working: they count as verified. New sign-ups set this to FALSE until they enter their code.
ALTER TABLE users ADD COLUMN email_verified BOOLEAN DEFAULT TRUE NOT NULL;
ALTER TABLE users ADD COLUMN verification_code_hash VARCHAR(255);
ALTER TABLE users ADD COLUMN verification_expires_at TIMESTAMP WITH TIME ZONE;

-- NULL split_type marks expenses saved before split details were stored.
ALTER TABLE expense ADD COLUMN split_type VARCHAR(20);
ALTER TABLE expense_split ADD COLUMN allocation NUMERIC(19,4);
CREATE INDEX idx_expense_split_expense ON expense_split(expense_id);
