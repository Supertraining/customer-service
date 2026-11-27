package ar.edu.utn.diplomatura.customerservice.exception;

public class ProductServiceException extends RuntimeException {

    public ProductServiceException(Long customerId, Throwable cause) {
        super("No se pudieron consultar los productos del cliente " + customerId + ".", cause);
    }
}
