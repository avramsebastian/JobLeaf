package com.seby.jobleaf.infrastructure.web.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Browsers ask every site for {@code /favicon.ico} on their own (for the tab icon), also when someone opens a backend
 * URL such as {@code /actuator/info} directly. The backend is an API without an icon (the frontend has its own), so
 * it answers "204 No Content": a valid, empty answer instead of a 404 error.
 * <p>
 * Not part of the OpenAPI contract on purpose: it is not an API endpoint, only an answer to the browser.
 */
@RestController
public class FaviconController {

    @GetMapping("/favicon.ico")
    public ResponseEntity<Void> favicon() {
        return ResponseEntity.noContent().build();
    }
}
