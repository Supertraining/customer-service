package ar.edu.utn.diplomatura.customerservice.controller;

import ar.edu.utn.diplomatura.customerservice.dto.CustomerRequestDTO;
import ar.edu.utn.diplomatura.customerservice.dto.CustomerResponseDTO;
import ar.edu.utn.diplomatura.customerservice.dto.ProductDTO;
import ar.edu.utn.diplomatura.customerservice.exception.ErrorResponse;
import ar.edu.utn.diplomatura.customerservice.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Clientes")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "JWT ausente o inválido", content = @Content)
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear cliente", description = "Requiere el rol ADMIN.")
    @ApiResponse(responseCode = "201", description = "Cliente creado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Datos del cliente inválidos",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "El rol no permite crear clientes", content = @Content)
    public CustomerResponseDTO create(@Valid @RequestBody CustomerRequestDTO request) {
        return service.create(request);
    }

    @GetMapping
    @Operation(summary = "Listar clientes", description = "Devuelve los clientes ordenados por ID. Requiere ADMIN o USER.")
    @ApiResponse(responseCode = "200", description = "Lista de clientes", useReturnTypeSchema = true)
    public List<CustomerResponseDTO> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar cliente", description = "Requiere ADMIN o USER.")
    @ApiResponse(responseCode = "200", description = "Cliente encontrado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "ID inválido",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Cliente inexistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CustomerResponseDTO findById(@PathVariable @Positive Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar cliente", description = "Requiere el rol ADMIN.")
    @ApiResponse(responseCode = "200", description = "Cliente actualizado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "ID o datos del cliente inválidos",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "El rol no permite actualizar clientes", content = @Content)
    @ApiResponse(responseCode = "404", description = "Cliente inexistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CustomerResponseDTO update(@PathVariable @Positive Long id, @Valid @RequestBody CustomerRequestDTO request) {
        return service.update(id, request);
    }

    @GetMapping("/{id}/products")
    @Operation(summary = "Consultar productos de un cliente",
            description = "Requiere ADMIN o USER. Consulta por Feign y devuelve una lista vacía si el cliente aún no tiene productos.")
    @ApiResponse(responseCode = "200", description = "Lista de productos del cliente", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "ID inválido",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Cliente inexistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "El servicio de productos no respondió correctamente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public List<ProductDTO> findProducts(@PathVariable @Positive Long id) {
        return service.findProducts(id);
    }
}
