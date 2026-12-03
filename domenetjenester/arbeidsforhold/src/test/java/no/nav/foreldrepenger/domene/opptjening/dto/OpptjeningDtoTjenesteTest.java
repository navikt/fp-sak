package no.nav.foreldrepenger.domene.opptjening.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import no.nav.foreldrepenger.behandling.BehandlingReferanse;
import no.nav.foreldrepenger.behandling.Skjæringstidspunkt;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingStatus;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingType;
import no.nav.foreldrepenger.behandlingslager.behandling.opptjening.Opptjening;
import no.nav.foreldrepenger.behandlingslager.behandling.personopplysning.RelasjonsRolleType;
import no.nav.foreldrepenger.behandlingslager.fagsak.FagsakYtelseType;
import no.nav.foreldrepenger.domene.arbeidsgiver.ArbeidsgiverTjeneste;
import no.nav.foreldrepenger.domene.opptjening.OpptjeningsperioderTjeneste;
import no.nav.foreldrepenger.domene.typer.AktørId;
import no.nav.foreldrepenger.domene.typer.Saksnummer;
import no.nav.foreldrepenger.skjæringstidspunkt.SkjæringstidspunktTjeneste;

@ExtendWith(MockitoExtension.class)
class OpptjeningDtoTjenesteTest {

    private static final Long BEHANDLING_ID = 1L;

    @Mock
    private OpptjeningsperioderTjeneste opptjeningsperioderTjeneste;
    @Mock
    private ArbeidsgiverTjeneste arbeidsgiverTjeneste;
    @Mock
    private SkjæringstidspunktTjeneste skjæringstidspunktTjeneste;

    private OpptjeningDtoTjeneste tjeneste;
    private BehandlingReferanse ref;

    @BeforeEach
    void setUp() {
        tjeneste = new OpptjeningDtoTjeneste(opptjeningsperioderTjeneste, arbeidsgiverTjeneste, skjæringstidspunktTjeneste);
        ref = new BehandlingReferanse(new Saksnummer("123"), 2L, FagsakYtelseType.FORELDREPENGER, BEHANDLING_ID, UUID.randomUUID(),
            BehandlingStatus.UTREDES, BehandlingType.FØRSTEGANGSSØKNAD, null, AktørId.dummy(), RelasjonsRolleType.MORA);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void skal_sette_flagg_for_aktivitet_som_kan_gi_opptjening_fra_fastsatt_opptjening(boolean harAktivitet) {
        var opptjening = mock(Opptjening.class);
        when(opptjening.getAktiv()).thenReturn(true);
        when(opptjening.getFom()).thenReturn(LocalDate.now().minusMonths(10));
        when(opptjening.getTom()).thenReturn(LocalDate.now());
        when(opptjening.harAktivitetSomKanGiOpptjening()).thenReturn(harAktivitet);
        when(opptjeningsperioderTjeneste.hentOpptjeningHvisFinnes(BEHANDLING_ID)).thenReturn(Optional.of(opptjening));
        var stp = Skjæringstidspunkt.builder().build();
        when(skjæringstidspunktTjeneste.getSkjæringstidspunkter(BEHANDLING_ID)).thenReturn(stp);
        when(opptjeningsperioderTjeneste.hentRelevanteOpptjeningAktiveterForSaksbehandling(ref, stp)).thenReturn(List.of());

        var dto = tjeneste.mapFra(ref).orElseThrow();

        assertThat(dto.isHarAktivitetSomKanGiOpptjening()).isEqualTo(harAktivitet);
    }
}
