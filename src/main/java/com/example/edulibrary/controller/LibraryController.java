package com.example.edulibrary.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    @GetMapping("/")
    public ResponseEntity<String> home() {
        return ResponseEntity.ok("Welcome to EduLibrary Corp");
    }

    @GetMapping("/library/books")
    public ResponseEntity<String> books() {
        return ResponseEntity.ok("Books endpoint for USER/LIBRARIAN/ADMIN");
    }

    @GetMapping("/library/manage")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<String> manageBooks() {
        return ResponseEntity.ok("Manage books endpoint for LIBRARIAN/ADMIN");
    }

    @GetMapping("/admin/users")
    public ResponseEntity<String> manageUsers() {
        return ResponseEntity.ok("Manage users endpoint for ADMIN only");
    }
}
