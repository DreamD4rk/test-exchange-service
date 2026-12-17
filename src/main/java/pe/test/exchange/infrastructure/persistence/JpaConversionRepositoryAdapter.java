package pe.test.exchange.infrastructure.persistence;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pe.test.exchange.domain.model.Conversion;
import pe.test.exchange.domain.repository.ConversionRepository;

@Repository
public class JpaConversionRepositoryAdapter implements ConversionRepository {
    private final SpringDataConversionRepository repository;

    public JpaConversionRepositoryAdapter(SpringDataConversionRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void guardar(Conversion conversion) {
        repository.saveAndFlush(ConversionJpaEntity.fromDomain(conversion));
    }
}
