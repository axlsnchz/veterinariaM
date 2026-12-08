package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Lo que Caja debe cobrar de una cita: el servicio de la consulta o un producto aplicado (vacuna, desparasitante).
 * El precio se COPIA al crear el cargo, así que cambiar el catálogo después no altera lo ya generado.
 * El inventario NO se descuenta aquí: Caja lo hará al cobrar con ProductoService.descontar.
 */
@Entity
@Getter
@Setter
@Table(indexes = @Index(columnList = "cita_id, estado"))
public class CargoPendiente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Cita cita;

    @ManyToOne(optional = false)
    private Mascota mascota;

    /** Presente cuando el cargo es el servicio de la cita. */
    @ManyToOne
    private Servicio servicio;

    /** Presente cuando el cargo es un producto aplicado. */
    @ManyToOne
    private Producto producto;

    @Column(nullable = false, length = 150)
    private String descripcion;

    private int cantidad = 1;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precioUnitario;

    private boolean aplicaIva = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EstadoCargo estado = EstadoCargo.PENDIENTE;

    @ManyToOne(optional = false)
    private Usuario creadoPor;

    @Column(nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();
}
