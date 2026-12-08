package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Renglón de un ticket con precio e IVA copiados al momento del cobro. */
@Entity
@Getter
@Setter
public class TicketRenglon {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Ticket ticket;

    @ManyToOne
    private CargoPendiente cargoPendiente;

    @ManyToOne
    private Servicio servicio;

    @ManyToOne
    private Producto producto;

    @Column(nullable = false, length = 150)
    private String descripcion;

    private int cantidad = 1;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precioUnitario;

    private boolean aplicaIva = true;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal;
}
