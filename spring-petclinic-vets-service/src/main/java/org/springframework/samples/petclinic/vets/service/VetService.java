package org.springframework.samples.petclinic.vets.service;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.samples.petclinic.auth.PasswordHasher;
import org.springframework.samples.petclinic.auth.UsernameGenerator;
import org.springframework.samples.petclinic.vets.model.AdminAccountRepository;
import org.springframework.samples.petclinic.vets.model.Specialty;
import org.springframework.samples.petclinic.vets.model.SpecialtyRepository;
import org.springframework.samples.petclinic.vets.model.Vet;
import org.springframework.samples.petclinic.vets.model.VetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VetService {

    private static final int MAX_USERNAME_LENGTH = 60;

    private final VetRepository vetRepository;
    private final SpecialtyRepository specialtyRepository;
    private final AdminAccountRepository adminAccountRepository;
    private final PasswordHasher passwordHasher;

    public VetService(
        VetRepository vetRepository,
        SpecialtyRepository specialtyRepository,
        AdminAccountRepository adminAccountRepository,
        PasswordHasher passwordHasher) {
        this.vetRepository = vetRepository;
        this.specialtyRepository = specialtyRepository;
        this.adminAccountRepository = adminAccountRepository;
        this.passwordHasher = passwordHasher;
    }

    @Cacheable("vets")
    public List<Vet> findAll() {
        return vetRepository.findAll();
    }

    public List<Specialty> findAllSpecialties() {
        return specialtyRepository.findAll();
    }

    @Transactional
    @CacheEvict(cacheNames = "vets", allEntries = true)
    public RegisteredVet register(String firstName, String lastName, List<Integer> specialtyIds) {
        String normalizedFirstName = requireName(firstName, "First name is required");
        String normalizedLastName = requireName(lastName, "Last name is required");
        String username = uniqueUsername(UsernameGenerator.generate(normalizedFirstName, normalizedLastName));
        String rawPassword = passwordHasher.generatePassword();

        Vet vet = new Vet();
        vet.setFirstName(normalizedFirstName);
        vet.setLastName(normalizedLastName);
        vet.setUsername(username);
        vet.setPasswordHash(passwordHasher.hash(rawPassword));
        if (specialtyIds != null && !specialtyIds.isEmpty()) {
            for (Specialty specialty : specialtyRepository.findAllById(specialtyIds)) {
                vet.addSpecialty(specialty);
            }
        }
        Vet saved = vetRepository.save(vet);
        return new RegisteredVet(saved, username, rawPassword);
    }

    private String uniqueUsername(String baseUsername) {
        String candidate = truncate(baseUsername, MAX_USERNAME_LENGTH);
        int suffix = 1;
        while (usernameExists(candidate)) {
            suffix++;
            String suffixText = String.valueOf(suffix);
            candidate = truncate(baseUsername, MAX_USERNAME_LENGTH - suffixText.length()) + suffixText;
        }
        return candidate;
    }

    private boolean usernameExists(String username) {
        return vetRepository.existsByUsername(username) || adminAccountRepository.existsByUsername(username);
    }

    private static String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static String requireName(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    public record RegisteredVet(Vet vet, String username, String password) {
    }
}
