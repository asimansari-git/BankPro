package com.screenprog.application.auth;

import com.screenprog.application.auth.dto.AdminRegisterDTO;
import com.screenprog.application.auth.dto.ChangePasswordDTO;
import com.screenprog.application.config.AdminProperties;
import com.screenprog.application.customer.Customer;
import com.screenprog.application.customer.CustomerRepository;
import com.screenprog.application.notification.EmailService;
import com.screenprog.application.notification.OtpService;
import com.screenprog.application.staff.Staff;
import com.screenprog.application.staff.StaffRepository;
import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service responsible for user credentials, authentication, JWT issuance,
 * password changes, and OTP-backed registration/reset email verification.
 */
@Service
public class AuthService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthService.class);

    private final UsersRepository usersRepository;
    private final CustomerRepository customerRepository;
    private final StaffRepository staffRepository;
    private final EmailService emailService;
    private final AdminProperties adminProperties;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authenticationManager;
    private final JsonWebTokenService jwtService;

    public AuthService(
            UsersRepository usersRepository,
            CustomerRepository customerRepository,
            StaffRepository staffRepository,
            EmailService emailService,
            AdminProperties adminProperties,
            PasswordEncoder encoder,
            AuthenticationManager authenticationManager,
            JsonWebTokenService jwtService) {
        this.usersRepository = usersRepository;
        this.customerRepository = customerRepository;
        this.staffRepository = staffRepository;
        this.emailService = emailService;
        this.adminProperties = adminProperties;
        this.encoder = encoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @PostConstruct
    public void createAdminIfNotExist() {
        if (!usersRepository.existsByUsername(adminProperties.username())) {
            String encoded = encoder.encode(adminProperties.password());
            var user = Users.builder()
                    .roles(List.of("ADMIN", "STAFF", "USER"))
                    .username(adminProperties.username())
                    .password(encoded)
                    .build();
            usersRepository.save(user);
        }
    }

    /**
     * Registers a new credential record after encoding its password.
     *
     * @param user the {@link Users} entity to persist
     * @return the persisted {@link Users} entity
     */
    public Users register(Users user) {
        LOGGER.info("Inside register");
        if (user.getUsername() == null) {
            throw new IllegalArgumentException("Username cannot be null");
        }
        if (usersRepository.existsByUsername(user.getUsername())) {
            throw new IllegalStateException("Username already exists");
        }
        user.setPassword(encoder.encode(user.getPassword()));
        return usersRepository.save(user);
    }

    /**
     * Registers an admin account with ADMIN, STAFF, and USER roles.
     *
     * @param adminRegisterDTO validated admin credentials
     */
    public void registerAdmin(AdminRegisterDTO adminRegisterDTO) {
        Users user = register(Users.builder()
                .username(adminRegisterDTO.username())
                .password(adminRegisterDTO.password())
                .roles(List.of("USER", "STAFF", "ADMIN"))
                .build());
        if (user == null) {
            throw new RuntimeException("Failed to create user");
        }
    }

    /**
     * Authenticates a user and issues a versioned JWT token.
     *
     * @param user {@link Users} carrying raw username and password
     * @return signed JWT string, or {@code null} if authentication fails
     */
    public String verify(Users user) {
        Authentication authentication = authenticationManager
                .authenticate(new UsernamePasswordAuthenticationToken(user.getUsername(), user.getPassword()));
        if (!authentication.isAuthenticated()) {
            return null;
        }
        long tv = 0L;
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            tv = principal.getTokenVersion();
        }
        return jwtService.generateToken(user.getUsername(), tv);
    }

    /**
     * Resolves the post-login frontend landing path for the authenticated user.
     *
     * @param user {@link Users} containing the username
     * @return relative frontend HTML path
     */
    public String getPath(Users user) {
        Users byUsername = usersRepository.findByUsername(user.getUsername());
        if (byUsername == null || byUsername.getRoles() == null) {
            return "User/Addaccount.html";
        }
        if (byUsername.getRoles().contains("ADMIN")) {
            return "Admin/staffCustomer.html";
        }
        if (byUsername.getRoles().contains("STAFF")) {
            return "Staff/Staffacces.html";
        }
        return customerRepository.findById(Long.valueOf(byUsername.getUsername()))
                .filter(c -> c.getAccount() != null && !c.getAccount().isEmpty())
                .map(c -> "User/Accountdetail.html")
                .orElse("User/Addaccount.html");
    }

    /**
     * Changes the password for an authenticated user and increments {@code tokenVersion}
     * to revoke previously issued JWTs.
     *
     * @param user password change payload
     * @return updated {@link Users} entity, or {@code null} if user record not found
     */
    @Transactional
    public Users changePassword(ChangePasswordDTO user) {
        Users userInDB = usersRepository.findByUsername(user.username());
        if (userInDB == null) {
            return null;
        }
        if (!encoder.matches(user.currentPass(), userInDB.getPassword())) {
            throw new IllegalArgumentException("Incorrect current password");
        }
        String encodedNewPass = encoder.encode(user.newPass());
        List<String> roles = userInDB.getRoles() != null ? userInDB.getRoles() : List.of();
        if (roles.contains("ADMIN")) {
            userInDB.setPassword(encodedNewPass);
            userInDB.setTokenVersion(userInDB.getTokenVersion() + 1);
            return usersRepository.save(userInDB);
        }
        if (roles.contains("STAFF")) {
            Staff staff = staffRepository.findByEmail(userInDB.getUsername());
            if (staff == null) {
                return null;
            }
            staff.setPassword(encodedNewPass);
            staffRepository.save(staff);
            userInDB.setPassword(encodedNewPass);
            userInDB.setTokenVersion(userInDB.getTokenVersion() + 1);
            return usersRepository.save(userInDB);
        }
        if (roles.contains("USER")) {
            Customer customer = customerRepository.findById(Long.valueOf(userInDB.getUsername())).orElse(null);
            if (customer == null) {
                return null;
            }
            customer.setPassword(encodedNewPass);
            customerRepository.save(customer);
            userInDB.setPassword(encodedNewPass);
            userInDB.setTokenVersion(userInDB.getTokenVersion() + 1);
            return usersRepository.save(userInDB);
        }
        return null;
    }

    /**
     * Dispatches a registration OTP if the email is not already registered to a customer.
     *
     * @param email recipient email address
     * @return status message
     */
    public String sendRegistrationEmail(String email) {
        if (customerRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Use a different email ID!\n" + email + " already exist.");
        }
        return emailService.sendOTP(email);
    }

    /**
     * Dispatches a password-reset OTP when the email belongs to an existing customer or staff member.
     *
     * @param email target email address
     * @return OTP dispatch status, or {@code null} if no matching account exists
     */
    public String verifyEmailForPassWord(String email) {
        if (customerRepository.existsByEmail(email) || staffRepository.existsByEmail(email)) {
            return emailService.sendOTP(email, OtpService.OtpPurpose.PASSWORD_RESET);
        }
        return null;
    }

    /**
     * Resets the password for a customer or staff member identified by email and revokes active JWTs.
     *
     * @param email account email
     * @param newPass raw new password
     * @return confirmation message
     */
    @Transactional
    public String changePassword(String email, String newPass) {
        String encoded = encoder.encode(newPass);
        Customer customer = customerRepository.findByEmail(email);
        if (customer != null) {
            customer.setPassword(encoded);
            Users byUsername = usersRepository.findByUsername(customer.getCustomerID().toString());
            if (byUsername != null) {
                byUsername.setPassword(encoded);
                byUsername.setTokenVersion(byUsername.getTokenVersion() + 1);
                usersRepository.save(byUsername);
            }
            customerRepository.save(customer);
            return "Password changed successfully";
        }
        Staff staff = staffRepository.findByEmail(email);
        if (staff != null) {
            staff.setPassword(encoded);
            Users byUsername = usersRepository.findByUsername(staff.getEmail());
            if (byUsername != null) {
                byUsername.setPassword(encoded);
                byUsername.setTokenVersion(byUsername.getTokenVersion() + 1);
                usersRepository.save(byUsername);
            }
            staffRepository.save(staff);
            return "Password changed successfully";
        }
        throw new IllegalArgumentException("User not found for email");
    }
}
