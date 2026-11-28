package com.gem.reps;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.gem.model.Estoque;

import java.util.List;
import java.util.Optional;

public interface EstoqueRepository extends JpaRepository<Estoque, Integer> {
    List<Estoque> findByPrincipioAtivoIgnoreCase(String principioAtivo);
    Optional<Estoque> findFirstByPrincipioAtivoIgnoreCase(String principioAtivo);
    List<Estoque> findByMedicamentoIdOrderByIdAsc(Integer medicamentoId);

    @Query("SELECT e FROM Estoque e LEFT JOIN FETCH e.medicamento m " +
       "WHERE m IS NULL OR m.ativo = true ORDER BY e.id")
    List<Estoque> findAllAtivos();

    // US-22: Busca por princípio ativo (parcial, case-insensitive)
    @Query("SELECT e FROM Estoque e LEFT JOIN FETCH e.medicamento m " +
           "WHERE (m IS NULL OR m.ativo = true) " +
           "AND LOWER(COALESCE(e.principioAtivo, m.principioAtivo, '')) LIKE LOWER(CONCAT('%', :termo, '%')) " +
           "ORDER BY e.id")
    List<Estoque> findAtivosByPrincipioAtivoContaining(String termo);

    // Alerta de vencimento: lotes cuja data_validade seja exatamente a data informada
    @Query("SELECT e FROM Estoque e LEFT JOIN FETCH e.medicamento " +
           "WHERE e.dataValidade = :data " +
           "ORDER BY e.principioAtivo")
    List<Estoque> findByDataValidade(@org.springframework.data.repository.query.Param("data") java.time.LocalDate data);
}
