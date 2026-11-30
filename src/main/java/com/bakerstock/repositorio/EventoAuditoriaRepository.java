package com.bakerstock.repositorio;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bakerstock.dominio.AccionAuditoria;
import com.bakerstock.dominio.EventoAuditoria;

public interface EventoAuditoriaRepository extends JpaRepository<EventoAuditoria, Long> {

	List<EventoAuditoria> findByUsuarioCorreoAndAccion(String usuarioCorreo, AccionAuditoria accion);

	@Query("""
			select e from EventoAuditoria e
			where (:usuario is null or lower(e.usuarioCorreo) like lower(concat('%', :usuario, '%')))
			  and (:accion is null or e.accion = :accion)
			  and (:desde is null or e.fechaHora >= :desde)
			  and (:hasta is null or e.fechaHora <= :hasta)
			order by e.fechaHora desc, e.id desc
			""")
	Page<EventoAuditoria> buscar(@Param("usuario") String usuario,
			@Param("accion") AccionAuditoria accion, @Param("desde") LocalDateTime desde,
			@Param("hasta") LocalDateTime hasta, Pageable pageable);
}