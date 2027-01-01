ALTER TABLE feedback_submissions
    ADD COLUMN subject VARCHAR(180) NOT NULL DEFAULT '',
    ADD COLUMN category VARCHAR(32) NOT NULL DEFAULT 'GENERAL';

ALTER TABLE feedback_submissions
    ADD CONSTRAINT ck_feedback_category
    CHECK (category IN ('WEBSITE_ISSUE', 'CONTENT_CORRECTION', 'SUGGESTION', 'GENERAL'));
