<?php
/**
 * Copy this file to `mail_config.php` (kept outside git) and fill in your real SMTP or Resend credentials.
 *
 * Gmail example (requires 2FA + Google App Password, NOT your main Gmail login password):
 *   'MAIL_HOST'       => 'smtp.gmail.com',
 *   'MAIL_PORT'       => '587',
 *   'MAIL_USERNAME'   => 'yourname@gmail.com',
 *   'MAIL_PASSWORD'   => 'xxxx xxxx xxxx xxxx',
 *   'MAIL_FROM_EMAIL' => 'yourname@gmail.com',
 *   'MAIL_FROM_NAME'  => 'MotoBuddy Security',
 *   'APP_ENV'         => 'production',
 */
return [
    'APP_ENV'         => 'development',
    'RESEND_API_KEY'  => '',
    'MAIL_HOST'       => '',
    'MAIL_PORT'       => '587',
    'MAIL_USERNAME'   => '',
    'MAIL_PASSWORD'   => '',
    'MAIL_FROM_EMAIL' => '',
    'MAIL_FROM_NAME'  => 'MotoBuddy Security',
];
