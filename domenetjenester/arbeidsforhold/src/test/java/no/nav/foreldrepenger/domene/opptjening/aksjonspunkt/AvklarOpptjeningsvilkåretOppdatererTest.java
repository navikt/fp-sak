package no.nav.foreldrepenger.domene.opptjening.aksjonspunkt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import no.nav.foreldrepenger.behandling.BehandlingReferanse;
import no.nav.foreldrepenger.behandling.aksjonspunkt.AksjonspunktOppdaterParameter;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingStatus;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingType;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkinnslagRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.opptjening.Opptjening;
import no.nav.foreldrepenger.behandlingslager.behandling.opptjening.OpptjeningRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.personopplysning.RelasjonsRolleType;
import no.nav.foreldrepenger.behandlingslager.behandling.vilkår.VilkårType;
import no.nav.foreldrepenger.behandlingslager.fagsak.FagsakYtelseType;
import no.nav.foreldrepenger.domene.opptjening.dto.AvklarOpptjeningsvilkåretDto;
import no.nav.foreldrepenger.domene.typer.AktørId;
import no.nav.foreldrepenger.domene.typer.Saksnummer;
import no.nav.vedtak.exception.FunksjonellException;

@ExtendWith(MockitoExtension.class)
class AvklarOpptjeningsvilkåretOppdatererTest {

    private static final Long BEHANDLING_ID = 1L;

    @Mock
    private OpptjeningRepository opptjeningRepository;
    @Mock
    private HistorikkinnslagRepository historikkinnslagRepository;

    private AvklarOpptjeningsvilkåretOppdaterer oppdaterer;
    private AksjonspunktOppdaterParameter param;

    @BeforeEach
    void setUp() {
        oppdaterer = new AvklarOpptjeningsvilkåretOppdaterer(opptjeningRepository, historikkinnslagRepository);
        var ref = new BehandlingReferanse(new Saksnummer("123"), 2L, FagsakYtelseType.FORELDREPENGER, BEHANDLING_ID, UUID.randomUUID(),
            BehandlingStatus.UTREDES, BehandlingType.FØRSTEGANGSSØKNAD, null, AktørId.dummy(), RelasjonsRolleType.MORA);
        param = new AksjonspunktOppdaterParameter(ref, dto(true));
    }

    @Test
    void skal_sette_vilkåret_til_oppfylt_når_det_finnes_aktivitet_som_kan_gi_opptjening() {
        var opptjening = mock(Opptjening.class);
        when(opptjening.harAktivitetSomKanGiOpptjening()).thenReturn(true);
        when(opptjeningRepository.finnOpptjening(BEHANDLING_ID)).thenReturn(Optional.of(opptjening));

        var resultat = oppdaterer.oppdater(dto(true), param);

        assertThat(resultat.getVilkårUtfallSomSkalLeggesTil()).anySatisfy(v -> assertThat(v.vilkårType()).isEqualTo(VilkårType.OPPTJENINGSVILKÅRET));
    }

    @Test
    void skal_feile_når_det_ikke_finnes_aktivitet_som_kan_gi_opptjening() {
        var opptjening = mock(Opptjening.class);
        when(opptjening.harAktivitetSomKanGiOpptjening()).thenReturn(false);
        when(opptjeningRepository.finnOpptjening(BEHANDLING_ID)).thenReturn(Optional.of(opptjening));
        var dto = dto(true);

        assertThatThrownBy(() -> oppdaterer.oppdater(dto, param)).isInstanceOf(FunksjonellException.class).hasMessageContaining("FP-093922");
    }

    @Test
    void skal_feile_når_opptjening_mangler() {
        when(opptjeningRepository.finnOpptjening(BEHANDLING_ID)).thenReturn(Optional.empty());
        var dto = dto(true);

        assertThatThrownBy(() -> oppdaterer.oppdater(dto, param)).isInstanceOf(FunksjonellException.class).hasMessageContaining("FP-093922");
    }

    private static AvklarOpptjeningsvilkåretDto dto(boolean erVilkårOk) {
        return new AvklarOpptjeningsvilkåretDto("begrunnelse", null, erVilkårOk);
    }
}
