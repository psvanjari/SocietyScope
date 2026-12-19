
package com.societyscope.dataimport.service;

import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.dataimport.repository.DataSourceRepository;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DataSourceService {

    private final DataSourceRepository dataSourceRepository;

    public DataSourceService(
            DataSourceRepository dataSourceRepository
    ) {
        this.dataSourceRepository = dataSourceRepository;
    }

    public DataSource requireActiveSourceByCode(String sourceCode) {

        if (sourceCode == null || sourceCode.isBlank()) {
            throw new BusinessValidationException(
                    "Data source code cannot be blank."
            );
        }

        String normalizedCode = sourceCode.trim();

        DataSource dataSource = dataSourceRepository
                .findBySourceCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Data source not found with code: " + normalizedCode
                ));

        if (!dataSource.isActive()) {
            throw new BusinessValidationException(
                    "Data source is inactive: " + normalizedCode
            );
        }

        return dataSource;
    }
}
