package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.Cliente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    String FILTRO = """
            where lower(concat(c.nombre, ' ', c.apellidos)) like lower(concat('%', :q, '%'))
               or c.telefono like concat('%', :q, '%')
               or lower(m.nombre) like lower(concat('%', :q, '%'))
               or m.id = :id
            """;

    @Query(value = "select distinct c from Cliente c left join c.mascotas m " + FILTRO,
            countQuery = "select count(distinct c) from Cliente c left join c.mascotas m " + FILTRO)
    Page<Cliente> buscar(@Param("q") String q, @Param("id") Long mascotaId, Pageable pageable);

    boolean existsByTelefono(String telefono);

    boolean existsByTelefonoAndIdNot(String telefono, Long id);

    Optional<Cliente> findByUsuarioId(Long usuarioId);
}
