import { describe, expect, it } from 'vitest';
import {
  validateRealEmailInput,
  validateRegistrationPassword,
} from '../utilities/emailValidation';

describe('Email & Password Security Validation', () => {
  it('blocks short fake gmail addresses, placeholder domains, and disposable inboxes', () => {
    expect(validateRealEmailInput('a@gmail.com')).not.toBeNull();
    expect(validateRealEmailInput('dsgf@gmail.com')).not.toBeNull();
    expect(validateRealEmailInput('test@mailinator.com')).not.toBeNull();
    expect(validateRealEmailInput('rider@yopmail.com')).not.toBeNull();
    expect(validateRealEmailInput('demo@example.com')).not.toBeNull();
    expect(validateRealEmailInput('fake@motobuddy.invalid')).not.toBeNull();
    expect(validateRealEmailInput('missing-at-sign.com')).not.toBeNull();
  });

  it('allows legitimate email formats and dotted gmail aliases of >= 6 chars', () => {
    expect(validateRealEmailInput('yogeshtemplab@gmail.com')).toBeNull();
    expect(validateRealEmailInput('a.b.cdef@gmail.com')).toBeNull();
    expect(validateRealEmailInput('rider@outlook.com')).toBeNull();
  });

  it('requires at least 8 chars with letter and digit on registration passwords', () => {
    expect(validateRegistrationPassword('123456')).not.toBeNull();
    expect(validateRegistrationPassword('onlyletters')).not.toBeNull();
    expect(validateRegistrationPassword('12345678')).not.toBeNull();
    expect(validateRegistrationPassword('Rider2026')).toBeNull();
  });
});
