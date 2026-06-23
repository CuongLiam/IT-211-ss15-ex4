package com.example.edulibrary.configuration;

import com.example.edulibrary.entity.AppUser;
import com.example.edulibrary.entity.Role;
import com.example.edulibrary.repository.RoleRepository;
import com.example.edulibrary.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.Set;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(RoleRepository roleRepository,
                               UserRepository userRepository,
                               PasswordEncoder passwordEncoder) {
        return args -> {
            Role userRole = roleRepository.findByName("USER")
                    .orElseGet(() -> roleRepository.save(new Role("USER")));
            Role librarianRole = roleRepository.findByName("LIBRARIAN")
                    .orElseGet(() -> roleRepository.save(new Role("LIBRARIAN")));
            Role adminRole = roleRepository.findByName("ADMIN")
                    .orElseGet(() -> roleRepository.save(new Role("ADMIN")));

            if (!userRepository.existsByUsername("user01")) {
                AppUser user = new AppUser();
                user.setUsername("user01");
                user.setPassword(passwordEncoder.encode("password123"));
                user.setEnabled(true);
                Set<Role> roles = new HashSet<>();
                roles.add(userRole);
                user.setRoles(roles);
                userRepository.save(user);
            }

            if (!userRepository.existsByUsername("librarian01")) {
                AppUser librarian = new AppUser();
                librarian.setUsername("librarian01");
                librarian.setPassword(passwordEncoder.encode("password123"));
                librarian.setEnabled(true);
                Set<Role> roles = new HashSet<>();
                roles.add(userRole);
                roles.add(librarianRole);
                librarian.setRoles(roles);
                userRepository.save(librarian);
            }

            if (!userRepository.existsByUsername("admin01")) {
                AppUser admin = new AppUser();
                admin.setUsername("admin01");
                admin.setPassword(passwordEncoder.encode("password123"));
                admin.setEnabled(true);
                Set<Role> roles = new HashSet<>();
                roles.add(userRole);
                roles.add(adminRole);
                admin.setRoles(roles);
                userRepository.save(admin);
            }
        };
    }
}
