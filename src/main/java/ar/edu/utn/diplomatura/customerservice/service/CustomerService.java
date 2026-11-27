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
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository repository;
    private final CustomerMapper mapper;
    private final ProductClient productClient;

    public CustomerService(CustomerRepository repository, CustomerMapper mapper, ProductClient productClient) {
        this.repository = repository;
        this.mapper = mapper;
        this.productClient = productClient;
    }

    public CustomerResponseDTO create(CustomerRequestDTO request) {
        return mapper.toResponse(repository.save(mapper.toEntity(request)));
    }

    public List<CustomerResponseDTO> findAll() {
        return repository.findAll(Sort.by("id")).stream().map(mapper::toResponse).toList();
    }

    public CustomerResponseDTO findById(Long id) {
        return mapper.toResponse(getCustomerOrThrow(id));
    }

    @Transactional
    public CustomerResponseDTO update(Long id, CustomerRequestDTO request) {
        Customer customer = getCustomerOrThrow(id);
        mapper.updateEntity(customer, request);
        return mapper.toResponse(customer);
    }

    public List<ProductDTO> findProducts(Long id) {
        getCustomerOrThrow(id);
        try {
            return productClient.getProductsByCustomer(id);
        } catch (FeignException exception) {
            throw new ProductServiceException(id, exception);
        }
    }

    private Customer getCustomerOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
    }
}
