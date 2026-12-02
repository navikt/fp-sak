package no.nav.foreldrepenger.økonomistøtte.simulering.tjeneste;

import static no.nav.foreldrepenger.økonomistøtte.OppdragTestDataHelper.lagOppdrag110;
import static no.nav.foreldrepenger.økonomistøtte.OppdragTestDataHelper.oppdragskontrollUtenOppdrag;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.Oppdrag110;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.Oppdragskontroll;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.Oppdragslinje150;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.Sats;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.Utbetalingsgrad;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.koder.KodeEndringLinje;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.koder.KodeFagområde;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.koder.KodeKlassifik;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.koder.KodeStatusLinje;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.koder.TypeSats;
import no.nav.foreldrepenger.domene.typer.Saksnummer;
import no.nav.foreldrepenger.økonomistøtte.simulering.klient.FpOppdragRestKlient;
import no.nav.foreldrepenger.økonomistøtte.simulering.klient.OppdragForventetNedetidException;
import no.nav.vedtak.exception.IntegrasjonException;

class SimuleringIntegrasjonTjenesteTest {

    private static final Long BEHANDLING_ID = 1234L;
    private static final Saksnummer SAKSNUMMER = new Saksnummer("123456");
    private static final LocalDate I_DAG = LocalDate.of(2026, 6, 15);

    private SimuleringIntegrasjonTjeneste integrasjonTjeneste;

    private final FpOppdragRestKlient restKlientMock = mock(FpOppdragRestKlient.class);

    @BeforeEach
    void setup() {
        integrasjonTjeneste = new SimuleringIntegrasjonTjeneste(restKlientMock);
    }

    @Test
    void test_skalFeileVedBehandlingIdNull() {
        var oppdragskontroll = mock(Oppdragskontroll.class);
        when(oppdragskontroll.getBehandlingId()).thenReturn(null);
        when(oppdragskontroll.getOppdrag110Liste()).thenReturn(List.of());
        var oppdragskontrollOpt = Optional.of(oppdragskontroll);
        assertThrows(NullPointerException.class, () -> integrasjonTjeneste.startSimulering(oppdragskontrollOpt, null, null));
    }

    @Test
    void test_skalFeileVedOppdraglisteNull() {
        var oppdragskontroll = mock(Oppdragskontroll.class);
        when(oppdragskontroll.getBehandlingId()).thenReturn(BEHANDLING_ID);
        when(oppdragskontroll.getOppdrag110Liste()).thenReturn(null);
        var oppdragskontrollOpt = Optional.of(oppdragskontroll);
        assertThrows(NullPointerException.class, () -> integrasjonTjeneste.startSimulering(oppdragskontrollOpt, null, null));
    }

    @Test
    void test_skalSendeRequestTilRestKlientNårOppdragskontrollHarOpphørTilBruker() {
        var oppdragskontroll = oppdragskontrollMedLinje(KodeFagområde.FP, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, LocalDate.now());
        integrasjonTjeneste.startSimulering(Optional.of(oppdragskontroll), null, null);
        verify(restKlientMock, atLeastOnce()).startSimulering(any(), any(), any());
    }

    @Test
    void test_skalIkkeStartSimuleringNårOppdraglisteEmpty() {
        var oppdragskontroll = oppdragskontrollUtenOppdrag(SAKSNUMMER, BEHANDLING_ID, 123L);
        integrasjonTjeneste.startSimulering(Optional.of(oppdragskontroll), null, null);
        verify(restKlientMock, never()).startSimulering(any(), any(), any());
    }

    @Test
    void test_skalFeileNårOppdragsystemKasterExsception() {
        doThrow(new OppdragForventetNedetidException())
            .when(restKlientMock).startSimulering(any(), any(), any());
        var oppdragskontroll = oppdragskontrollMedLinje(KodeFagområde.FP, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, LocalDate.now());
        var oppdragskontrollOpt = Optional.of(oppdragskontroll);
        assertThatThrownBy(() -> integrasjonTjeneste.startSimulering(oppdragskontrollOpt, null, null))
            .isInstanceOf(IntegrasjonException.class)
            .hasMessageContaining(OppdragForventetNedetidException.MELDING);
        verify(restKlientMock, atLeastOnce()).startSimulering(any(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = KodeFagområde.class, names = {"FPREF", "SVPREF"})
    void skalIkkeSimulereRefusjonTilArbeidsgiver(KodeFagområde refusjonFagområde) {
        var oppdragskontroll = oppdragskontrollMedLinje(refusjonFagområde, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, I_DAG.minusMonths(1));
        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(oppdragskontroll, I_DAG)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = KodeFagområde.class, names = {"FP", "SVP", "REFUTG"})
    void skalSimulereOpphørForDirekteutbetalingTilBruker(KodeFagområde brukerFagområde) {
        var oppdragskontroll = oppdragskontrollMedLinje(brukerFagområde, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, I_DAG);
        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(oppdragskontroll, I_DAG)).isTrue();
    }

    @Test
    void skalIkkeSimulereNårIngenLinjerHarEndrOgOpph() {
        var oppdragskontroll = oppdragskontrollUtenOppdrag(SAKSNUMMER, BEHANDLING_ID);
        var oppdrag110 = lagOppdrag110(oppdragskontroll, 1L, KodeFagområde.FP, false, false, false);
        leggTilLinje(oppdrag110, 1L, KodeEndringLinje.NY, null, I_DAG.minusMonths(1));
        leggTilLinje(oppdrag110, 2L, KodeEndringLinje.NY, KodeStatusLinje.OPPH, I_DAG.minusMonths(1));
        leggTilLinje(oppdrag110, 3L, KodeEndringLinje.ENDR, null, I_DAG.minusMonths(1));
        leggTilLinje(oppdrag110, 4L, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, null);

        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(oppdragskontroll, I_DAG)).isFalse();
    }

    @Test
    void skalSimulereNårTidligsteOpphørsdatoErSisteDagIInneværendeMåned() {
        var sisteDagIInneværendeMåned = LocalDate.of(2026, 6, 30);
        var oppdragskontroll = oppdragskontrollMedLinje(KodeFagområde.FP, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, sisteDagIInneværendeMåned);
        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(oppdragskontroll, I_DAG)).isTrue();
    }

    @Test
    void skalIkkeSimulereNårTidligsteOpphørsdatoErFørsteINesteMånedEllerSenere() {
        var førsteINesteMåned = LocalDate.of(2026, 7, 1);
        var senereIFremtiden = LocalDate.of(2026, 8, 15);

        var påGrense = oppdragskontrollMedLinje(KodeFagområde.FP, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, førsteINesteMåned);
        var etterGrense = oppdragskontrollMedLinje(KodeFagområde.FP, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, senereIFremtiden);

        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(påGrense, I_DAG)).isFalse();
        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(etterGrense, I_DAG)).isFalse();
    }

    @Test
    void skalHåndtereÅrsskifteVedDatoGrense() {
        var nyttårsaften = LocalDate.of(2026, 12, 31);
        var førsteJanuar = LocalDate.of(2027, 1, 1);

        var opphørIDesember = oppdragskontrollMedLinje(KodeFagområde.FP, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, nyttårsaften);
        var opphørIJanuar = oppdragskontrollMedLinje(KodeFagområde.FP, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, førsteJanuar);

        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(opphørIDesember, nyttårsaften)).isTrue();
        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(opphørIJanuar, nyttårsaften)).isFalse();
    }

    @Test
    void skalBrukeTidligsteOpphørsdatoPåTversAvBrukerOppdragOgIgnorereRefusjon() {
        var oppdragskontroll = oppdragskontrollUtenOppdrag(SAKSNUMMER, BEHANDLING_ID);
        var refusjonOppdrag = lagOppdrag110(oppdragskontroll, 1L, KodeFagområde.FPREF, false, true, false);
        leggTilLinje(refusjonOppdrag, 1L, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, LocalDate.of(2026, 4, 1));

        var brukerOppdrag = lagOppdrag110(oppdragskontroll, 2L, KodeFagområde.FP, false, false, false);
        leggTilLinje(brukerOppdrag, 2L, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, LocalDate.of(2026, 7, 1));

        // Kun fremtidig opphør til bruker (refusjon i fortid skal ignoreres) -> ingen simulering
        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(oppdragskontroll, I_DAG)).isFalse();

        // Legger til opphør til bruker i inneværende måned -> min(datoStatusFom) blir 2026-06-20 -> skal simulere
        leggTilLinje(brukerOppdrag, 3L, KodeEndringLinje.ENDR, KodeStatusLinje.OPPH, LocalDate.of(2026, 6, 20));
        assertThat(SimuleringIntegrasjonTjeneste.erOppdragskontrollGyldigOgHarOppdragÅSimulere(oppdragskontroll, I_DAG)).isTrue();
    }

    private static Oppdragskontroll oppdragskontrollMedLinje(KodeFagområde fagområde,
                                                             KodeEndringLinje endringLinje,
                                                             KodeStatusLinje statusLinje,
                                                             LocalDate datoStatusFom) {
        var oppdragskontroll = oppdragskontrollUtenOppdrag(SAKSNUMMER, BEHANDLING_ID);
        var oppdrag110 = lagOppdrag110(oppdragskontroll, 1L, fagområde, false, fagområde.gjelderRefusjonTilArbeidsgiver(), false);
        leggTilLinje(oppdrag110, 10L, endringLinje, statusLinje, datoStatusFom);
        return oppdragskontroll;
    }

    private static void leggTilLinje(Oppdrag110 oppdrag110,
                                     Long delytelseId,
                                     KodeEndringLinje endringLinje,
                                     KodeStatusLinje statusLinje,
                                     LocalDate datoStatusFom) {
        Oppdragslinje150.builder()
            .medKodeEndringLinje(endringLinje)
            .medKodeStatusLinje(statusLinje)
            .medDatoStatusFom(datoStatusFom)
            .medVedtakId("456")
            .medDelytelseId(delytelseId)
            .medKodeKlassifik(KodeKlassifik.FPF_ARBEIDSTAKER)
            .medVedtakFomOgTom(I_DAG, I_DAG)
            .medSats(Sats.på(1000L))
            .medTypeSats(TypeSats.DAG)
            .medUtbetalesTilId("12345678901")
            .medUtbetalingsgrad(Utbetalingsgrad._100)
            .medOppdrag110(oppdrag110)
            .build();
    }
}
