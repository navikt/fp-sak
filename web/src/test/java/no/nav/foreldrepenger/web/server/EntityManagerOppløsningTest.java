package no.nav.foreldrepenger.web.server;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import no.nav.vedtak.felles.testutilities.cdi.CdiAwareExtension;

@ExtendWith(CdiAwareExtension.class)
class EntityManagerOppløsningTest {

    @Inject
    @Any
    private Instance<EntityManager> entityManagers;

    @Test
    void skal_kunne_velge_entity_manager_uten_å_avgrense_til_default() {
        assertThat(entityManagers.get()).isNotNull();
    }
}
