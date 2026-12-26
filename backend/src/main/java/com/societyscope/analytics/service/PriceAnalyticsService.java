package com.societyscope.analytics.service;

import com.societyscope.analytics.dto.CreatePriceRecordRequest;
import com.societyscope.analytics.dto.PriceAnalyticsSummaryDto;
import com.societyscope.analytics.dto.PriceRecordDto;
import com.societyscope.analytics.entity.PriceRecord;
import com.societyscope.analytics.entity.PriceVerificationStatus;
import com.societyscope.analytics.entity.TransactionType;
import com.societyscope.analytics.repository.PriceAnalyticsRepository;
import com.societyscope.analytics.repository.PriceRecordRepository;
import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.dataimport.service.DataSourceService;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.service.GeographyService;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.society.entity.Society;
import com.societyscope.society.service.SocietyService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PriceAnalyticsService {

    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 50;

    private final PriceRecordRepository priceRecordRepository;
    private final PriceAnalyticsRepository priceAnalyticsRepository;
    private final GeographyService geographyService;
    private final SocietyService societyService;
    private final DataSourceService dataSourceService;

    public PriceAnalyticsService(
            PriceRecordRepository priceRecordRepository,
            PriceAnalyticsRepository priceAnalyticsRepository,
            GeographyService geographyService,
            SocietyService societyService,
            DataSourceService dataSourceService
    ) {
        this.priceRecordRepository = priceRecordRepository;
        this.priceAnalyticsRepository = priceAnalyticsRepository;
        this.geographyService = geographyService;
        this.societyService = societyService;
        this.dataSourceService = dataSourceService;
    }

    @Transactional
    public PriceRecordDto createPriceRecord(CreatePriceRecordRequest request) {
        Locality locality = geographyService.requireLocalityByCode(request.localityCode());
        Society society = request.societyId() != null
                ? societyService.requireSocietyById(request.societyId())
                : null;
        DataSource dataSource = dataSourceService.requireActiveSourceByCode(request.sourceCode());

        PriceRecord record = new PriceRecord(
                locality,
                society,
                dataSource,
                request.transactionType(),
                request.priceInr(),
                request.areaStatus(),
                request.areaSqft(),
                request.roomConfiguration(),
                request.bhk(),
                request.observedAt()
        );

        PriceRecord saved = priceRecordRepository.save(record);
        return PriceRecordDto.from(saved);
    }

    public PriceAnalyticsSummaryDto getLocalitySummary(
            String localityCode,
            TransactionType transactionType,
            Short bhk
    ) {
        validateSummaryInputs(transactionType, bhk);
        Locality locality = geographyService.requireLocalityByCode(localityCode);
        return priceAnalyticsRepository.summarizeByLocality(
                locality.getId(),
                locality.getLocalityCode(),
                locality.getLocalityName(),
                transactionType,
                bhk
        );
    }

    public PriceAnalyticsSummaryDto getSocietySummary(
            Long societyId,
            TransactionType transactionType,
            Short bhk
    ) {
        validateSummaryInputs(transactionType, bhk);
        Society society = societyService.requireSocietyById(societyId);
        Locality locality = society.getLocality();
        return priceAnalyticsRepository.summarizeBySociety(
                society.getId(),
                society.getSocietyName(),
                locality.getLocalityCode(),
                locality.getLocalityName(),
                transactionType,
                bhk
        );
    }

    public PageResponse<PriceRecordDto> listPriceRecordsForModeration(
            PriceVerificationStatus status,
            int page,
            int size
    ) {
        PriceVerificationStatus effectiveStatus = status != null ? status : PriceVerificationStatus.PENDING;
        int safePage = Math.max(0, page);
        int safeSize = Math.max(MIN_PAGE_SIZE, Math.min(size, MAX_PAGE_SIZE));
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "observedAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );
        Page<PriceRecordDto> results = priceRecordRepository
                .findByVerificationStatus(effectiveStatus, pageable)
                .map(PriceRecordDto::from);
        return PageResponse.from(results);
    }

    @Transactional
    public PriceRecordDto verifyPriceRecord(Long id) {
        PriceRecord record = requirePriceRecordById(id);
        record.verify();
        return PriceRecordDto.from(priceRecordRepository.save(record));
    }

    @Transactional
    public PriceRecordDto rejectPriceRecord(Long id) {
        PriceRecord record = requirePriceRecordById(id);
        record.reject();
        return PriceRecordDto.from(priceRecordRepository.save(record));
    }

    private PriceRecord requirePriceRecordById(Long id) {
        return priceRecordRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Price record not found with id: " + id));
    }

    private static void validateSummaryInputs(TransactionType transactionType, Short bhk) {
        if (transactionType == null) {
            throw new BusinessValidationException("transactionType is required");
        }
        if (bhk != null && bhk <= 0) {
            throw new BusinessValidationException("bhk must be positive");
        }
    }
}
