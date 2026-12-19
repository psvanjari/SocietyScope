
package com.societyscope.dataimport.repository;

import com.societyscope.dataimport.entity.DataSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DataSourceRepository
        extends JpaRepository<DataSource, Long> {

    Optional<DataSource> findBySourceCodeIgnoreCase(String sourceCode);
}
