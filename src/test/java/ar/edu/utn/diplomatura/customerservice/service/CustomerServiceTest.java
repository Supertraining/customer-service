package ar.edu.utn.diplomatura.customerservice.service;

import ar.edu.utn.diplomatura.customerservice.client.ProductClient;
import ar.edu.utn.diplomatura.customerservice.dto.CustomerRequestDTO;
import ar.edu.utn.diplomatura.customerservice.dto.CustomerResponseDTO;
import ar.edu.utn.diplomatura.customerservice.dto.ProductDTO;
import ar.edu.utn.diplomatura.customerservice.entity.Customer;
import ar.edu.utn.diplomatura.customerservice.exception.CustomerNotFoundException;
import ar.edu.utn.diplomatura.customerservice.exception.ProductServiceException;
import ar.edu.utn.diplomatura.customerservice.mapper.CustomerMapper;
import ar.edu.utn.diplomatura.customerservice.repository.CustomerRepository;
import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CustomerServiceTest {

    private final CustomerRepository repository = mock(CustomerRepository.class);
    private final ProductClient productClient = mock(ProductClient.class);
    private final CustomerService service = new CustomerService(repository, new CustomerMapper(), productClient);
    private final CustomerRequestDTO request = new CustomerRequestDTO(
            "Ana", "100", "ana@example.test", new BigDecimal("0.10"));

    @Test
    void mapsThePersistedIdentityOnCreation() {
        when(repository.save(any(Customer.class))).thenAnswer(call -> {
            Customer customer = call.getArgument(0);
            ReflectionTestUtils.setField(customer, "id", 7L);
            return customer;
        });

        assertThat(service.create(request)).isEqualTo(
                new CustomerResponseDTO(7L, "Ana", "100", "ana@example.test", new BigDecimal("0.10")));
    }

    @Test
    void updatesDetailsKeepingTheCustomerId() {
        givenExistingCustomer();

        assertThat(service.update(7L, request)).isEqualTo(
                new CustomerResponseDTO(7L, "Ana", "100", "ana@example.test", new BigDecimal("0.10")));
    }

    @Test
    void rejectsUnknownCustomersWithoutCallingProducts() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(7L)).isInstanceOf(CustomerNotFoundException.class);
        assertThatThrownBy(() -> service.update(7L, request)).isInstanceOf(CustomerNotFoundException.class);
        assertThatThrownBy(() -> service.findProducts(7L)).isInstanceOf(CustomerNotFoundException.class);
        verifyNoInteractions(productClient);
    }

    @Test
    void returnsProductsOfAnExistingCustomer() {
        givenExistingCustomer();
        var product = new ProductDTO(3L, "Tarjeta", 7L);
        when(productClient.getProductsByCustomer(7L)).thenReturn(List.of(product));

        assertThat(service.findProducts(7L)).containsExactly(product);
    }

    @Test
    void preservesTheEmptyRemoteResult() {
        givenExistingCustomer();
        when(productClient.getProductsByCustomer(7L)).thenReturn(List.of());

        assertThat(service.findProducts(7L)).isEmpty();
    }

    @Test
    void translatesRemoteFailureAndPreservesItsCause() {
        givenExistingCustomer();
        FeignException cause = mock(FeignException.class);
        when(productClient.getProductsByCustomer(7L)).thenThrow(cause);

        assertThatThrownBy(() -> service.findProducts(7L))
                .isInstanceOf(ProductServiceException.class).hasCause(cause);
    }

    private void givenExistingCustomer() {
        Customer customer = new Customer("Nombre anterior", "101", "anterior@example.test", BigDecimal.ZERO);
        ReflectionTestUtils.setField(customer, "id", 7L);
        when(repository.findById(7L)).thenReturn(Optional.of(customer));
    }
}
