package ar.edu.utn.diplomatura.customerservice.mapper;

import ar.edu.utn.diplomatura.customerservice.dto.CustomerRequestDTO;
import ar.edu.utn.diplomatura.customerservice.dto.CustomerResponseDTO;
import ar.edu.utn.diplomatura.customerservice.entity.Customer;
import org.springframework.stereotype.Component;

@Component
public class CustomerMapper {

    public Customer toEntity(CustomerRequestDTO request) {
        return new Customer(request.name(), request.document(), request.email(), request.balance());
    }

    public CustomerResponseDTO toResponse(Customer customer) {
        return new CustomerResponseDTO(
                customer.getId(), customer.getName(), customer.getDocument(), customer.getEmail(), customer.getBalance());
    }

    public void updateEntity(Customer customer, CustomerRequestDTO request) {
        customer.updateDetails(request.name(), request.document(), request.email(), request.balance());
    }
}
