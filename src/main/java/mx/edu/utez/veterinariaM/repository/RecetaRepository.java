package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.Receta;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecetaRepository extends JpaRepository<Receta, Long> {
}
