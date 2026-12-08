package mx.edu.utez.veterinariaM.repository;

import jakarta.persistence.LockModeType;
import mx.edu.utez.veterinariaM.model.Rol;
import mx.edu.utez.veterinariaM.model.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreoIgnoreCase(String correo);

    Optional<Usuario> findByToken(String token);

    boolean existsByCorreoIgnoreCase(String correo);

    List<Usuario> findByRolAndActivoTrueOrderByNombre(Rol rol);

    @Query("""
            select u from Usuario u
            where u.rol <> mx.edu.utez.veterinariaM.model.Rol.CLIENTE
              and lower(concat(u.nombre, ' ', u.apellidos, ' ', u.correo)) like lower(concat('%', :q, '%'))
              and (:rol is null or u.rol = :rol)
              and (:activo is null or u.activo = :activo)
            """)
    Page<Usuario> buscar(@Param("q") String q, @Param("rol") Rol rol, @Param("activo") Boolean activo, Pageable pageable);

    /** Bloquea la fila del veterinario mientras se guarda una cita (evita dos citas al mismo tiempo). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> bloquearAgenda(@Param("id") Long id);
}
