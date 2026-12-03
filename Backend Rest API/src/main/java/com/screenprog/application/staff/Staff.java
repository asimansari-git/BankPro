package com.screenprog.application.staff;

import com.screenprog.application.auth.Users;
import jakarta.persistence.*;
import lombok.Data;

import java.util.List;




@Entity
@Data
public class Staff {
    //TODO: add all the attributes of staff
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long staffId;
    private String firstName;
    private String lastName;
    @Column(unique = true)
    private String email;
    private String phoneNumber;
    private String address;
    private String password;
    private List<String> roles;

    public Users toUser() {
        return new Users(null,email, password, roles);
    }
}
