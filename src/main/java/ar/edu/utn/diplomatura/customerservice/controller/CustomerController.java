package ar.edu.utn.diplomatura.customerservice.controller;

import ar.edu.utn.diplomatura.customerservice.dto.CustomerRequestDTO;
import ar.edu.utn.diplomatura.customerservice.dto.CustomerResponseDTO;
import ar.edu.utn.diplomatura.customerservice.dto.ProductDTO;
import ar.edu.utn.diplomatura.customerservice.service.CustomerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponseDTO create(@Valid @RequestBody CustomerRequestDTO request) {
        return service.create(request);
    }

    @GetMapping
    public List<CustomerResponseDTO> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public CustomerResponseDTO findById(@PathVariable @Positive Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public CustomerResponseDTO update(@PathVariable @Positive Long id, @Valid @RequestBody CustomerRequestDTO request) {
        return service.update(id, request);
    }

    @GetMapping("/{id}/products")
    public List<ProductDTO> findProducts(@PathVariable @Positive Long id) {
        return service.findProducts(id);
    }
}
