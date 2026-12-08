package no.nav.foreldrepenger.økonomistøtte.simulering.tjeneste;

import static no.nav.foreldrepenger.økonomistøtte.simulering.klient.OppdragsKontrollDtoMapper.tilDto;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.Oppdragskontroll;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.Oppdragslinje150;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.koder.KodeEndringLinje;
import no.nav.foreldrepenger.behandlingslager.økonomioppdrag.koder.KodeStatusLinje;
import no.nav.foreldrepenger.kontrakter.simulering.resultat.v1.SimuleringResultatDto;
import no.nav.foreldrepenger.økonomistøtte.simulering.klient.FpOppdragRestKlient;

@ApplicationScoped
public class SimuleringIntegrasjonTjeneste {

    private static final Logger LOG = LoggerFactory.getLogger(SimuleringIntegrasjonTjeneste.class);

    private FpOppdragRestKlient restKlient;

    public SimuleringIntegrasjonTjeneste() {
        // CDI
    }

    @Inject
    public SimuleringIntegrasjonTjeneste(FpOppdragRestKlient restKlient) {
        this.restKlient = restKlient;
    }

    public void startSimulering(Optional<Oppdragskontroll> oppdragskontrollOpt, UUID behandlingUuid, String saksnummer) {
        if (oppdragskontrollOpt.isPresent() && erOppdragskontrollGyldigOgHarOppdragÅSimulere(oppdragskontrollOpt.get())) {
            restKlient.startSimulering(tilDto(oppdragskontrollOpt.get()), behandlingUuid, saksnummer);
        } else {
            if (oppdragskontrollOpt.isPresent()) {
                LOG.info("Ingen oppdrag brukerutbetaling som skal simuleres for behandling {}", oppdragskontrollOpt.get().getBehandlingId());
            } else {
                LOG.info("Ingen oppdrag å simulere fordi oppdragskontroll er null");
            }
        }
    }

    /*
     * Skal simulere dersom det finnes en opphørslinje for bruker med endringsdato i inneværende måned eller tidligere.
     * Forbedringer:
     * a) mer presisjon rundt inneværende måned
     * b) input som angir om det er kun endring i beregning eller mottaker-fordeling, eller om periode-lengder i
     *    Beregningsresultat er endret til færre dager tom denne måneden.
     */
    static boolean erOppdragskontrollGyldigOgHarOppdragÅSimulere(Oppdragskontroll oppdragskontroll) {
        return erOppdragskontrollGyldigOgHarOppdragÅSimulere(oppdragskontroll, LocalDate.now());
    }

    static boolean erOppdragskontrollGyldigOgHarOppdragÅSimulere(Oppdragskontroll oppdragskontroll, LocalDate iDag) {
        Objects.requireNonNull(oppdragskontroll.getBehandlingId());
        Objects.requireNonNull(oppdragskontroll.getOppdrag110Liste());
        var førsteDagINesteMåned = iDag.with(TemporalAdjusters.firstDayOfNextMonth());
        var førsteDagInneværendeMåned = iDag.with(TemporalAdjusters.firstDayOfMonth());
        return finnTidligsteOpphørsdatoForBruker(oppdragskontroll).filter(dato -> dato.isBefore(førsteDagINesteMåned)).isPresent()
            || finnTidligsteNyUtbetalingTilBruker(oppdragskontroll).filter(dato -> dato.isBefore(førsteDagInneværendeMåned)).isPresent();
    }

    private static Optional<LocalDate> finnTidligsteOpphørsdatoForBruker(Oppdragskontroll oppdragskontroll) {
        return oppdragskontroll.getOppdrag110Liste().stream()
            .filter(oppdrag -> !oppdrag.getKodeFagomrade().gjelderRefusjonTilArbeidsgiver())
            .flatMap(oppdrag -> oppdrag.getOppdragslinje150Liste().stream())
            .filter(SimuleringIntegrasjonTjeneste::erOpphørsEndring)
            .map(Oppdragslinje150::getDatoStatusFom)
            .filter(Objects::nonNull)
            .min(LocalDate::compareTo);
    }

    private static Optional<LocalDate> finnTidligsteNyUtbetalingTilBruker(Oppdragskontroll oppdragskontroll) {
        return oppdragskontroll.getOppdrag110Liste().stream()
            .filter(oppdrag -> !oppdrag.getKodeFagomrade().gjelderRefusjonTilArbeidsgiver())
            .flatMap(oppdrag -> oppdrag.getOppdragslinje150Liste().stream())
            .filter(ol150 -> KodeEndringLinje.NY.equals(ol150.getKodeEndringLinje()))
            .map(Oppdragslinje150::getDatoVedtakFom)
            .filter(Objects::nonNull)
            .min(LocalDate::compareTo);
    }

    private static boolean erOpphørsEndring(Oppdragslinje150 linje) {
        return KodeEndringLinje.ENDR.equals(linje.getKodeEndringLinje())
            && KodeStatusLinje.OPPH.equals(linje.getKodeStatusLinje());
    }

    public Optional<SimuleringResultatDto> hentResultat(Long behandlingId, UUID behandlingUuid, String saksnummer) {
        Objects.requireNonNull(behandlingId, "Utviklerfeil: behandlingId kan ikke være null");
        return restKlient.hentResultat(behandlingId, behandlingUuid, saksnummer);
    }

    public static boolean harFeilutbetaling(SimuleringResultatDto simuleringResultatDto) {
        return simuleringResultatDto.sumFeilutbetaling() != null && simuleringResultatDto.sumFeilutbetaling() != 0;
    }
}
