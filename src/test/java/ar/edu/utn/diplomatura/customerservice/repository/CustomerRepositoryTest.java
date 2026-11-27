package ar.edu.utn.diplomatura.customerservice.repository;

import ar.edu.utn.diplomatura.customerservice.entity.Customer;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CustomerRepositoryTest {

    @Autowired
    private CustomerRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void preservesDecimalBalanceWhenReloadedFromDatabase() {
        Customer customer = repository.saveAndFlush(
                new Customer("Ana", "100", "ana@example.test", new BigDecimal("0.10")));
        entityManager.clear();

        assertThat(repository.findById(customer.getId()))
                .get().extracting(Customer::getBalance).isEqualTo(new BigDecimal("0.10"));
    }
}
