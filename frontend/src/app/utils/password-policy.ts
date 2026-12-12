export interface PasswordPolicyResult {
  valid: boolean;
  error: string | null;
  checks: {
    minLength: boolean;
    hasUpper: boolean;
    hasLower: boolean;
    hasSpecial: boolean;
  };
}

export function evaluatePasswordPolicy(password: string): PasswordPolicyResult {
  const value = password || '';
  const checks = {
    minLength: value.length >= 8,
    hasUpper: /[A-Z]/.test(value),
    hasLower: /[a-z]/.test(value),
    hasSpecial: /[^A-Za-z0-9\s]/.test(value)
  };

  if (!checks.minLength) {
    return { valid: false, error: 'Password must be at least 8 characters long.', checks };
  }
  if (!checks.hasUpper) {
    return { valid: false, error: 'Password must contain at least 1 capital letter (A-Z).', checks };
  }
  if (!checks.hasLower) {
    return { valid: false, error: 'Password must contain at least 1 small letter (a-z).', checks };
  }
  if (!checks.hasSpecial) {
    return { valid: false, error: 'Password must contain at least 1 special character (e.g. !@#$%^&*).', checks };
  }

  return { valid: true, error: null, checks };
}
