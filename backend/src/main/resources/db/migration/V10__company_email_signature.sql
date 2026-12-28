ALTER TABLE email_provider_account
    ADD COLUMN signature_html MEDIUMTEXT NULL AFTER reply_to_email;
