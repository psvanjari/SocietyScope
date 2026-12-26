package com.societyscope.analytics.dto;

import com.societyscope.analytics.entity.PriceRecord;
import com.societyscope.analytics.entity.PriceVerificationStatus;
import com.societyscope.analytics.entity.TransactionType;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.society.entity.Society;

import java.math.BigDecimal;
import java.time.Instant;

public record PriceRecordDto(
        Long id,
        String localityCode,
        String localityName,
        Long societyId,
        String societyName,
        String sourceCode,
        String sourceName,
        TransactionType transactionType,
        BigDecimal priceInr,
        CarpetAreaStatus areaStatus,
        BigDecimal areaSqft,
        RoomConfiguration roomConfiguration,
        Short bhk,
        Instant observedAt,
        PriceVerificationStatus verificationStatus,
        Instant createdAt
) {

    public static PriceRecordDto from(PriceRecord record) {
        Society society = record.getSociety();
        return new PriceRecordDto(
                record.getId(),
                record.getLocality().getLocalityCode(),
                record.getLocality().getLocalityName(),
                society != null ? society.getId() : null,
                society != null ? society.getSocietyName() : null,
                record.getDataSource().getSourceCode(),
                record.getDataSource().getSourceName(),
                record.getTransactionType(),
                record.getPriceInr(),
                record.getAreaStatus(),
                record.getAreaSqft(),
                record.getRoomConfiguration(),
                record.getBhk(),
                record.getObservedAt(),
                record.getVerificationStatus(),
                record.getCreatedAt()
        );
    }
}
