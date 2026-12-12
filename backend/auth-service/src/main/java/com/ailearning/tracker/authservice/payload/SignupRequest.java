package com.ailearning.tracker.authservice.payload;

import lombok.Getter;
import lombok.Setter;
import java.util.List;
import java.util.Set;

@Getter
@Setter
public class SignupRequest {
    private String firstName;
    private String lastName;
    private String username;
    private String email;
    private String password;
    private String confirmPassword;
    private List<Long> interestIds;
    private List<String> interestNames;
    private Set<String> role;
}
