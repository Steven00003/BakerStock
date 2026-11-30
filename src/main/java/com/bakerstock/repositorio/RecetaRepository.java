package com.bakerstock.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.bakerstock.dominio.Receta;

public interface RecetaRepository extends JpaRepository<Receta, Long> {

	boolean existsByNombreIgnoreCase(String nombre);

	Optional<Receta> findByNombreIgnoreCase(String nombre);

	@EntityGraph(attributePaths = {"insumos", "insumos.insumo", "insumos.insumo.lotes", "producto"})
	Optional<Receta> findWithInsumosById(Long id);

	@EntityGraph(attributePaths = {"insumos", "insumos.insumo", "insumos.insumo.lotes", "producto"})
	List<Receta> findAllByOrderByNombreAsc();
}