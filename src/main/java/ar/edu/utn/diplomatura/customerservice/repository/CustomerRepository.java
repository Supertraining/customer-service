package ar.edu.utn.diplomatura.customerservice.repository;

import ar.edu.utn.diplomatura.customerservice.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
}
