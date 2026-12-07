const EMAIL_REGEX = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

const BLOCKED_TLDS = new Set([
  'local',
  'test',
  'invalid',
  'example',
  'localhost',
  'internal',
]);

const BLOCKED_DOMAINS = new Set([
  'example.com',
  'example.org',
  'example.net',
  'test.com',
  'test.org',
  'test.net',
  'localhost',
  'motobuddy.com',
  'motobuddy.local',
  'fake.com',
  'fake.in',
  'fake.org',
  'asdf.com',
  'qwerty.com',
  'abc.com',
  'xyz.com',
  'mailinator.com',
  'yopmail.com',
  'tempmail.com',
  'temp-mail.org',
  'temp-mail.io',
  '10minutemail.com',
  '10minutemail.net',
  'guerrillamail.com',
  'guerrillamail.net',
  'sharklasers.com',
  'trashmail.com',
  'trashmail.net',
  'throwawaymail.com',
  'getnada.com',
  'maildrop.cc',
  'fakeinbox.com',
  'dispostable.com',
  'burnermail.io',
  'mohmal.com',
  'emailondeck.com',
  'tempail.com',
  'mintemail.com',
  'discard.email',
  'inboxbear.com',
  'spamgourmet.com',
  'mytemp.email',
  'tempmailo.com',
  'mailnesia.com',
]);

export function validateRealEmailInput(rawEmail: string): string | null {
  const email = rawEmail.trim().toLowerCase();
  if (!email || email.length > 100 || !EMAIL_REGEX.test(email)) {
    return 'Please enter a valid email address (e.g. yourname@gmail.com).';
  }
  const atIdx = email.indexOf('@');
  const local = email.slice(0, atIdx);
  const domain = email.slice(atIdx + 1);
  const tld = domain.split('.').pop() ?? '';

  if (BLOCKED_TLDS.has(tld)) {
    return 'Placeholder or local test email domains are not allowed.';
  }
  if (BLOCKED_DOMAINS.has(domain)) {
    return 'Disposable or test email domains are not permitted. Use your real inbox.';
  }
  if (domain === 'gmail.com' || domain === 'googlemail.com') {
    const canonical = local.split('+')[0].replace(/\./g, '');
    if (canonical.length < 6) {
      return 'Invalid Gmail address. Real Gmail usernames contain at least 6 characters.';
    }
  }
  return null;
}

export function validateRegistrationPassword(password: string): string | null {
  if (password.length < 8) {
    return 'Password must be at least 8 characters long.';
  }
  if (!/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) {
    return 'Password must include at least one letter and one number.';
  }
  return null;
}
