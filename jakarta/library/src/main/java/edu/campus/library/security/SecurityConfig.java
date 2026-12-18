package edu.campus.library.security;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.security.enterprise.authentication.mechanism.http.BasicAuthenticationMechanismDefinition;
import jakarta.security.enterprise.credential.Credential;
import jakarta.security.enterprise.credential.UsernamePasswordCredential;
import jakarta.security.enterprise.identitystore.CredentialValidationResult;
import jakarta.security.enterprise.identitystore.IdentityStore;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.Set;

@ApplicationScoped
@BasicAuthenticationMechanismDefinition
public class SecurityConfig implements IdentityStore {

    private static final Map<String, Account> ACCOUNTS = Map.of(
            "librarian", new Account("librarian.pass", "LIBRARIAN_PASS", "librarian", "STAFF"),
            "student", new Account("student.pass", "STUDENT_PASS", "student@campus.edu", "MEMBER"));

    @Override
    public CredentialValidationResult validate(Credential credential) {
        if (!(credential instanceof UsernamePasswordCredential usernamePassword)) {
            return CredentialValidationResult.INVALID_RESULT;
        }

        Account account = ACCOUNTS.get(usernamePassword.getCaller());
        if (account == null) {
            return CredentialValidationResult.INVALID_RESULT;
        }

        String expectedPassword = configuredPassword(account.passwordProperty(), account.passwordEnvironment());
        String providedPassword = usernamePassword.getPasswordAsString();
        if (expectedPassword == null || expectedPassword.isBlank() || providedPassword == null
                || !MessageDigest.isEqual(expectedPassword.getBytes(StandardCharsets.UTF_8),
                providedPassword.getBytes(StandardCharsets.UTF_8))) {
            return CredentialValidationResult.INVALID_RESULT;
        }

        return new CredentialValidationResult(account.principalName(), Set.of(account.role()));
    }

    @Override
    public Set<String> getCallerGroups(CredentialValidationResult result) {
        return result.getCallerGroups();
    }

    private static String configuredPassword(String property, String environmentVariable) {
        String password = System.getProperty(property);
        return password == null || password.isBlank() ? System.getenv(environmentVariable) : password;
    }

    private record Account(String passwordProperty, String passwordEnvironment,
                           String principalName, String role) { }
}
