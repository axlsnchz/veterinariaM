package mx.edu.utez.veterinariaM.repository;

import mx.edu.utez.veterinariaM.model.EstadoTicket;
import mx.edu.utez.veterinariaM.model.Ticket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    List<Ticket> findByEstadoAndCreadoEnBetweenOrderByCreadoEnDesc(EstadoTicket estado, LocalDateTime desde, LocalDateTime hasta);

    Page<Ticket> findByCreadoEnBetweenOrderByCreadoEnDescIdDesc(LocalDateTime desde, LocalDateTime hasta, Pageable pageable);

    List<Ticket> findByClienteIdOrderByCreadoEnDescIdDesc(Long clienteId);
}
