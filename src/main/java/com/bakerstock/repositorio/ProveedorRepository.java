package com.bakerstock.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bakerstock.dominio.Proveedor;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

	boolean existsByNit(String nit);

	Optional<Proveedor> findByNit(String nit);

	List<Proveedor> findAllByOrderByNombreAsc();

}
