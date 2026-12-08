package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.Consulta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ConsultaRepository extends JpaRepository<Consulta, Long> {

    Optional<Consulta> findByCitaId(Long citaId);

    boolean existsByCitaId(Long citaId);

    Page<Consulta> findByMascotaIdOrderByFechaDescIdDesc(Long mascotaId, Pageable pageable);

    Optional<Consulta> findFirstByMascotaIdOrderByFechaDescIdDesc(Long mascotaId);

    /** Solo fecha y peso: la gráfica no necesita cargar consultas completas. */
    interface PesoRegistro {
        LocalDateTime getFecha();

        BigDecimal getPeso();
    }

    List<PesoRegistro> findTop30ByMascotaIdOrderByFechaDesc(Long mascotaId);
}
