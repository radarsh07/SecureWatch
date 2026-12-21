package com.securewatch.alert;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertNoteRepository extends JpaRepository<AlertNote, Long> {

    List<AlertNote> findByAlertIdOrderByIdAsc(Long alertId);
}
