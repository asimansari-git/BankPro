package com.screenprog.application.repo;

import com.screenprog.application.for_optimization.CustomerDetails;
import com.screenprog.application.model.Customer;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Tuple;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    boolean existsByEmail(String email);

    Customer findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Customer c WHERE c.customerID = :id")
    Optional<Customer> findByIdWithLock(@Param("id") Long id);

    @Query("SELECT customerID, firstName, lastName, dob, email FROM Customer")
    List<Tuple> findCustomerDetailsForFrontend();

    @Query("SELECT new com.screenprog.application.for_optimization.CustomerDetails(c.customerID, c.firstName, c.lastName, c.dob, c.email) FROM Customer c")
    Page<CustomerDetails> findCustomerDetailsPage(Pageable pageable);

    Customer findByCustomerID(Long aLong);

    @EntityGraph(attributePaths = {"account", "account.card"})
    Optional<Customer> findWithAccountsByCustomerID(Long customerID);
}
