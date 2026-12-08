package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Corte de caja del día: desglose por método de pago y diferencia entre efectivo esperado y contado. */
@Entity
@Getter
@Setter
@Table(indexes = @Index(columnList = "fechaCorte"))
public class CorteCaja {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate fechaCorte;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal efectivoEsperado = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal efectivoContado = BigDecimal.ZERO;

    /** efectivoContado - efectivoEsperado (positivo sobrante, negativo faltante). */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal diferencia = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalTransferencia = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalTarjeta = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalVentas = BigDecimal.ZERO;

    private int cantidadTickets;

    @Column(length = 300)
    private String observaciones;

    @ManyToOne(optional = false)
    private Usuario creadoPor;

    @Column(nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    public String getFolio() {
        return id == null ? "" : String.format("COR-%05d", id);
    }

    public String getDiferenciaTexto() {
        if (diferencia == null || diferencia.signum() == 0) return "Cuadra";
        if (diferencia.signum() < 0) return "Faltante $" + diferencia.abs().toPlainString();
        return "Sobrante $" + diferencia.toPlainString();
    }

    public String getDiferenciaClase() {
        if (diferencia == null || diferencia.signum() == 0) return "estado estado-activo";
        return diferencia.signum() < 0 ? "alerta alerta-roja" : "alerta alerta-amarilla";
    }
}
