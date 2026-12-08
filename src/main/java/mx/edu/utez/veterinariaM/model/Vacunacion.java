package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Vacuna o desparasitación aplicada: una línea de la cartilla. {@code proximaDosis} alimenta el recordatorio del módulo 7. */
@Entity
@Getter
@Setter
@Table(indexes = @Index(columnList = "mascota_id, fechaAplicacion"))
public class Vacunacion {
    /** Ventana de "próxima": hasta estos días antes de la próxima dosis se muestra en amarillo. */
    public static final int DIAS_PROXIMA = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Mascota mascota;

    @ManyToOne(optional = false)
    private Consulta consulta;

    @ManyToOne(optional = false)
    private Producto producto;

    /** Nombre del producto al momento de aplicarlo. */
    @Column(nullable = false, length = 100)
    private String nombreProducto;

    @Column(nullable = false, length = 40)
    private String lote;

    @Column(nullable = false)
    private LocalDate fechaAplicacion;

    private LocalDate proximaDosis;

    @ManyToOne(optional = false)
    private Usuario creadoPor;

    @Column(nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    /** Días para la próxima dosis (negativo si ya venció); null si no hay próxima dosis. */
    public Long getDiasParaProxima() {
        return proximaDosis == null ? null : ChronoUnit.DAYS.between(LocalDate.now(), proximaDosis);
    }

    public boolean isVencida() {
        Long d = getDiasParaProxima();
        return d != null && d < 0;
    }

    public boolean isProxima() {
        Long d = getDiasParaProxima();
        return d != null && d >= 0 && d <= DIAS_PROXIMA;
    }
}
