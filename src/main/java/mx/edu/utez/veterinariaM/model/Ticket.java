package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Ticket de cobro. Los tickets pagados no se editan ni se borran; solo el ADMIN puede cancelarlos con motivo.
 */
@Entity
@Getter
@Setter
@Table(indexes = @Index(columnList = "creadoEn"))
public class Ticket {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 20)
    private String folio;

    /** Null cuando es venta de mostrador sin consulta. */
    @ManyToOne
    private Cita cita;

    @ManyToOne
    private Cliente cliente;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal descuentoPorcentaje = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal descuentoMonto = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal iva = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private MetodoPago metodoPago;

    @Column(precision = 10, scale = 2)
    private BigDecimal montoRecibido;

    @Column(precision = 10, scale = 2)
    private BigDecimal cambio;

    /** Solo referencia o folio de autorización; nunca datos bancarios ni números de tarjeta. */
    @Column(length = 60)
    private String referenciaPago;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EstadoTicket estado = EstadoTicket.PAGADO;

    @Column(length = 250)
    private String motivoCancelacion;

    @ManyToOne
    private Usuario canceladoPor;

    private LocalDateTime canceladoEn;

    @ManyToOne(optional = false)
    private Usuario creadoPor;

    @Column(nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    @OneToMany(mappedBy = "ticket", cascade = CascadeType.PERSIST)
    @OrderBy("id ASC")
    private List<TicketRenglon> renglones = new ArrayList<>();
}
