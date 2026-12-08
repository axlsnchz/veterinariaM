package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Entity
@Getter
@Setter
public class Mascota {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Especie especie;

    @Column(length = 60)
    private String raza;

    @Column(length = 10)
    private String sexo;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaNacimiento;

    @Column(length = 150)
    private String senas;

    private boolean esterilizado;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(columnDefinition = "MEDIUMBLOB")
    private byte[] foto;

    private String fotoTipo;

    private boolean activo = true;

    /** Fecha de baja (por ejemplo, si falleció). */
    private LocalDate fechaBaja;

    @ManyToOne(optional = false)
    private Cliente cliente;

    /** ID visible de la mascota y de su expediente clínico. */
    public String getCodigo() {
        return id == null ? "" : String.format("MAS-%05d", id);
    }

    public boolean isTieneFoto() {
        return fotoTipo != null;
    }
}
