package ar.edu.utn.diplomatura.customerservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.math.BigDecimal;

@Entity
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 30)
    private String document;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal balance;

    protected Customer() {
    }

    public Customer(String name, String document, String email, BigDecimal balance) {
        updateDetails(name, document, email, balance);
    }

    public void updateDetails(String name, String document, String email, BigDecimal balance) {
        this.name = name;
        this.document = document;
        this.email = email;
        this.balance = balance;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDocument() {
        return document;
    }

    public String getEmail() {
        return email;
    }

    public BigDecimal getBalance() {
        return balance;
    }
}
