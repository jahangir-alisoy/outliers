package com.outliers.controller;

import com.outliers.dto.response.PersonResponse;
import com.outliers.dto.response.ProfileResponse;
import com.outliers.service.UserService;
import com.outliers.util.constants.ApiPaths;
import com.outliers.util.enums.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiPaths.USERS)
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @GetMapping
    public ResponseEntity<List<PersonResponse>> search(@RequestParam(required = false) Role role,
                                                       @RequestParam(required = false) String q) {
        return ResponseEntity.ok(userService.search(role, q));
    }

    @GetMapping(ApiPaths.BY_ID)
    public ResponseEntity<ProfileResponse> profile(@PathVariable Long id) {
        return ResponseEntity.ok(userService.profile(id));
    }
}
