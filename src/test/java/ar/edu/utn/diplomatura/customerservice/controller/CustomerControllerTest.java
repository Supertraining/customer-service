package ar.edu.utn.diplomatura.customerservice.controller;

import ar.edu.utn.diplomatura.customerservice.dto.ProductDTO;
import ar.edu.utn.diplomatura.customerservice.exception.CustomerNotFoundException;
import ar.edu.utn.diplomatura.customerservice.exception.ProductServiceException;
import ar.edu.utn.diplomatura.customerservice.service.CustomerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CustomerController.class)
@AutoConfigureMockMvc(addFilters = false)
class CustomerControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CustomerService service;

    @ParameterizedTest
    @ValueSource(strings = {"{", "{}", "{\"name\":\"Ana\",\"document\":\"100\",\"email\":\"bad\",\"balance\":0.10}",
            "{\"name\":\"Ana\",\"document\":\"100\",\"email\":\"ana@example.test\",\"balance\":0.001}"})
    void rejectsInvalidCustomerBodies(String body) throws Exception {
        mvc.perform(post("/customers").contentType("application/json").content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(service);
    }

    @Test
    void rejectsInvalidPathIds() throws Exception {
        for (String id : List.of("0", "no-es-un-id")) {
            mvc.perform(get("/customers/" + id))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        }
        verifyNoInteractions(service);
    }

    @Test
    void returnsProductsAndControlledErrors() throws Exception {
        when(service.findProducts(1L)).thenReturn(List.of(new ProductDTO(4L, "Tarjeta", 1L)));
        when(service.findProducts(2L)).thenThrow(new CustomerNotFoundException(2L));
        when(service.findProducts(3L)).thenThrow(new ProductServiceException(3L, new IllegalStateException("detalle interno")));

        mvc.perform(get("/customers/1/products"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(4));
        mvc.perform(get("/customers/2/products"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(get("/customers/3/products"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("No se pudieron consultar los productos del cliente 3."));
    }
}
