package org.springframework.samples.petclinic.vets.service;

import java.util.Locale;
import java.util.Optional;

import org.springframework.samples.petclinic.auth.AuthPrincipal;
import org.springframework.samples.petclinic.auth.PasswordHasher;
import org.springframework.samples.petclinic.auth.PetclinicRole;
import org.springframework.samples.petclinic.auth.TokenService;
import org.springframework.samples.petclinic.vets.model.AdminAccount;
import org.springframework.samples.petclinic.vets.model.AdminAccountRepository;
import org.springframework.samples.petclinic.vets.model.Vet;
import org.springframework.samples.petclinic.vets.model.VetRepository;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final VetRepository vetRepository;
    private final AdminAccountRepository adminAccountRepository;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;

    public AuthService(
        VetRepository vetRepository,
        AdminAccountRepository adminAccountRepository,
        PasswordHasher passwordHasher,
        TokenService tokenService) {
        this.vetRepository = vetRepository;
        this.adminAccountRepository = adminAccountRepository;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
    }

    public Optional<AuthPrincipal> authenticate(String rawUsername, String rawPassword) {
        if (rawUsername == null || rawUsername.isBlank() || rawPassword == null || rawPassword.isEmpty()) {
            return Optional.empty();
        }
        String username = rawUsername.trim().toLowerCase(Locale.ROOT);
        Optional<Vet> vet = vetRepository.findByUsername(username);
        if (vet.isPresent()) {
            Vet found = vet.get();
            if (passwordHasher.matches(rawPassword, found.getPasswordHash())) {
                return Optional.of(new AuthPrincipal(username, PetclinicRole.VET, found.getId(),
                    found.getFirstName(), found.getLastName()));
            }
            return Optional.empty();
        }
        Optional<AdminAccount> admin = adminAccountRepository.findByUsername(username);
        if (admin.isPresent()) {
            AdminAccount found = admin.get();
            if (passwordHasher.matches(rawPassword, found.getPasswordHash())) {
                return Optional.of(new AuthPrincipal(username, PetclinicRole.ADMIN, null,
                    found.getFirstName(), found.getLastName()));
            }
        }
        return Optional.empty();
    }

    public String issueToken(AuthPrincipal principal) {
        return tokenService.issue(principal);
    }
}
