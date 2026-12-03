package com.screenprog.application.model;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.*;

import java.util.List;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Users{
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;
    @Column(unique = true, nullable = false)
    private String username;
    private String password;
    @Builder.Default
    private List<String> roles = List.of();
    @Builder.Default
    private long tokenVersion = 0L;

    public Users(Long id, String username, String password, List<String> roles) {
        this(id, username, password, roles, 0L);
    }

}
