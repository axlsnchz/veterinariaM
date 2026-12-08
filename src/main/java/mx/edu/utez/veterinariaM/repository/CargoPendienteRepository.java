package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.CargoPendiente;
import mx.edu.utez.veterinariaM.model.EstadoCargo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CargoPendienteRepository extends JpaRepository<CargoPendiente, Long> {

    List<CargoPendiente> findByCitaIdOrderById(Long citaId);

    boolean existsByCitaIdAndEstado(Long citaId, EstadoCargo estado);
}
