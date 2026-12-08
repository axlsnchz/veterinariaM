package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Entity
@Getter
@Setter
public class Producto {
    public static final int DIAS_ALERTA_CADUCIDAD = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CategoriaProducto categoria;

    /** Código o SKU, siempre en mayúsculas. Único. */
    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precioVenta;

    private int stockMinimo;

    /** Solo cambia con entradas y salidas (MovimientoInventario), nunca desde el formulario. */
    private int existencia = 0;

    @Column(nullable = false, length = 100)
    private String proveedor;

    private boolean requiereReceta;

    /** Caducidad más próxima de los lotes que han entrado (aproximación: no se lleva existencia por lote). */
    private LocalDate proximaCaducidad;

    private boolean activo = true;

    @ManyToOne
    private Usuario creadoPor;
    private LocalDateTime creadoEn = LocalDateTime.now();
    @ManyToOne
    private Usuario modificadoPor;
    private LocalDateTime modificadoEn;

    /** Existencia en o por debajo del mínimo (se muestra en rojo). */
    public boolean isBajoStock() {
        return existencia <= stockMinimo;
    }

    /** Días que faltan para caducar (negativo si ya caducó); null si no hay caducidad. */
    public Long getDiasParaCaducar() {
        return proximaCaducidad == null ? null : ChronoUnit.DAYS.between(LocalDate.now(), proximaCaducidad);
    }

    /** Caduca en 30 días o menos, o ya caducó, y todavía hay existencia (se muestra en amarillo). */
    public boolean isPorCaducar() {
        Long dias = getDiasParaCaducar();
        return dias != null && existencia > 0 && dias <= DIAS_ALERTA_CADUCIDAD;
    }
}