package com.shreshth.erp.common;

/**
 * Sealed hierarchy of domain exceptions mapped cleanly to RFC 9457 ProblemDetail responses.
 */
public sealed abstract class DomainException extends RuntimeException
        permits DomainException.ResourceNotFoundException,
                DomainException.DuplicateResourceException,
                DomainException.BusinessRuleViolationException,
                DomainException.TenantIsolationException,
                DomainException.AccountLockedException,
                DomainException.RateLimitExceededException,
                DomainException.UnauthorizedException {

    protected DomainException(String message) {
        super(message);
    }

    public static final class ResourceNotFoundException extends DomainException {
        public ResourceNotFoundException(String message) {
            super(message);
        }
    }

    public static final class DuplicateResourceException extends DomainException {
        public DuplicateResourceException(String message) {
            super(message);
        }
    }

    public static final class BusinessRuleViolationException extends DomainException {
        public BusinessRuleViolationException(String message) {
            super(message);
        }
    }

    public static final class TenantIsolationException extends DomainException {
        public TenantIsolationException(String message) {
            super(message);
        }
    }

    public static final class AccountLockedException extends DomainException {
        public AccountLockedException(String message) {
            super(message);
        }
    }

    public static final class RateLimitExceededException extends DomainException {
        public RateLimitExceededException(String message) {
            super(message);
        }
    }

    public static final class UnauthorizedException extends DomainException {
        public UnauthorizedException(String message) {
            super(message);
        }
    }
}
