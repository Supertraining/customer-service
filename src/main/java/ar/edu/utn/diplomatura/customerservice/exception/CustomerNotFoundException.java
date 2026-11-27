package ar.edu.utn.diplomatura.customerservice.exception;

public class CustomerNotFoundException extends RuntimeException {

    public CustomerNotFoundException(Long id) {
        super("No se encontró un cliente con ID " + id + ".");
    }
}
