package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.CorteCaja;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface CorteCajaRepository extends JpaRepository<CorteCaja, Long> {

    Page<CorteCaja> findAllByOrderByCreadoEnDescIdDesc(Pageable pageable);

    List<CorteCaja> findByFechaCorteOrderByCreadoEnDescIdDesc(LocalDate fechaCorte);
}
