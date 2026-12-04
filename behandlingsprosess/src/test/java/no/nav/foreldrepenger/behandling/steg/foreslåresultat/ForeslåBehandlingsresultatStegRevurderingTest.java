package no.nav.foreldrepenger.behandling.steg.foreslåresultat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import no.nav.foreldrepenger.behandlingskontroll.BehandlingskontrollKontekst;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingResultatType;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingStegType;
import no.nav.foreldrepenger.behandlingslager.behandling.Behandlingsresultat;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingÅrsakType;
import no.nav.foreldrepenger.behandlingslager.behandling.KonsekvensForYtelsen;
import no.nav.foreldrepenger.behandlingslager.behandling.repository.BehandlingRepositoryProvider;
import no.nav.foreldrepenger.behandlingslager.testutilities.behandling.ScenarioMorSøkerForeldrepenger;
import no.nav.foreldrepenger.dbstoette.EntityManagerAwareTest;

class ForeslåBehandlingsresultatStegRevurderingTest extends EntityManagerAwareTest {

    private BehandlingRepositoryProvider repositoryProvider;

    @BeforeEach
    void setUp() {
        repositoryProvider = new BehandlingRepositoryProvider(getEntityManager());
    }

    @ParameterizedTest(name = "Tilbakehopp til {0}")
    @EnumSource(value = BehandlingStegType.class, names = { "FORESLÅ_BEHANDLINGSRESULTAT", "BEREGN_YTELSE" })
    void skal_fjerne_konsekvenser_ved_tilbakehopp_til_eller_forbi_steget(BehandlingStegType tilSteg) {
        var original = ScenarioMorSøkerForeldrepenger.forFødsel().lagre(repositoryProvider);
        var revurdering = ScenarioMorSøkerForeldrepenger.forFødsel()
            .medOriginalBehandling(original, BehandlingÅrsakType.RE_ENDRING_FRA_BRUKER)
            .medBehandlingsresultat(Behandlingsresultat.builder()
                .medBehandlingResultatType(BehandlingResultatType.FORELDREPENGER_ENDRET)
                .leggTilKonsekvensForYtelsen(KonsekvensForYtelsen.ENDRING_I_UTTAK))
            .lagre(repositoryProvider);
        assertThat(hentKonsekvenser(revurdering.getId())).containsExactly(KonsekvensForYtelsen.ENDRING_I_UTTAK);

        var behandlingRepository = repositoryProvider.getBehandlingRepository();
        var kontekst = new BehandlingskontrollKontekst(revurdering, behandlingRepository.taSkriveLås(revurdering));
        var steg = new ForeslåBehandlingsresultatStegRevurdering(repositoryProvider, null);
        steg.vedHoppOverBakover(kontekst, null, tilSteg, BehandlingStegType.FORESLÅ_VEDTAK);

        assertThat(hentKonsekvenser(revurdering.getId())).isEmpty();
    }

    private List<KonsekvensForYtelsen> hentKonsekvenser(Long behandlingId) {
        return repositoryProvider.getBehandlingsresultatRepository().hent(behandlingId).getKonsekvenserForYtelsen();
    }
}
