package com.securewatch.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Head of the audit hash chain (a single row that is locked while appending). */
@Entity
@Table(name = "audit_chain")
@Getter
@Setter
public class AuditChain {

    static final int ROW_ID = 1;
    static final String GENESIS_HASH = "0".repeat(64);

    @Id
    private Integer id;
    private long lastId;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 64)
    private String lastHash;
}
