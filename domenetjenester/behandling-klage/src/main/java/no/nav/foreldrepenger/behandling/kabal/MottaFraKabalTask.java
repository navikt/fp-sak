package no.nav.foreldrepenger.behandling.kabal;

import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import no.nav.foreldrepenger.behandlingskontroll.BehandlingskontrollTjeneste;
import no.nav.foreldrepenger.behandlingslager.behandling.Behandling;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingResultatType;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingStegType;
import no.nav.foreldrepenger.behandlingslager.behandling.Behandlingsresultat;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingsresultatRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.aksjonspunkt.AksjonspunktDefinisjon;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkAktør;
import no.nav.foreldrepenger.behandlingslager.behandling.repository.BehandlingLås;
import no.nav.foreldrepenger.behandlingslager.behandling.repository.BehandlingRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.repository.BehandlingRepositoryProvider;
import no.nav.foreldrepenger.behandlingslager.task.BehandlingProsessTask;
import no.nav.foreldrepenger.behandlingsprosess.prosessering.BehandlingProsesseringTjeneste;
import no.nav.foreldrepenger.behandlingsprosess.prosessering.HenleggBehandlingTjeneste;
import no.nav.foreldrepenger.domene.typer.JournalpostId;
import no.nav.foreldrepenger.produksjonsstyring.behandlingenhet.BehandlendeEnhetTjeneste;
import no.nav.vedtak.felles.prosesstask.api.ProsessTask;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;

@ApplicationScoped
@ProsessTask(value = "kabal.mottafrakabal", prioritet = 2, maxFailedRuns = 1)
public class MottaFraKabalTask extends BehandlingProsessTask {

    public static final String HENDELSETYPE_KEY = "hendelse";
    public static final String UTFALL_KEY = "utfall";
    public static final String JOURNALPOST_KEY = "journalpostId";
    public static final String KABALREF_KEY = "kabalReferanse";

    private static final Set<KabalUtfall> UTEN_VURDERING = Set.of(KabalUtfall.TRUKKET, KabalUtfall.HENLAGT, KabalUtfall.HEVET, KabalUtfall.RETUR);
    private static final Set<KabalUtfall> HENLEGGELSE = Set.of(KabalUtfall.TRUKKET, KabalUtfall.HENLAGT, KabalUtfall.HEVET);

    private BehandlingRepository behandlingRepository;
    private BehandlingsresultatRepository behandlingsresultatRepository;
    private BehandlingskontrollTjeneste behandlingskontrollTjeneste;
    private BehandlingProsesseringTjeneste behandlingProsesseringTjeneste;
    private BehandlendeEnhetTjeneste behandlendeEnhetTjeneste;
    private HenleggBehandlingTjeneste henleggBehandlingTjeneste;
    private KabalTjeneste kabalTjeneste;

    MottaFraKabalTask() {
        // for CDI proxy
    }

    @Inject
    public MottaFraKabalTask(BehandlingRepositoryProvider repositoryProvider,
                             BehandlingskontrollTjeneste behandlingskontrollTjeneste,
                             BehandlingProsesseringTjeneste behandlingProsesseringTjeneste,
                             BehandlendeEnhetTjeneste behandlendeEnhetTjeneste,
                             HenleggBehandlingTjeneste henleggBehandlingTjeneste,
                             KabalTjeneste kabalTjeneste) {
        super(repositoryProvider.getBehandlingLåsRepository());
        this.behandlingRepository = repositoryProvider.getBehandlingRepository();
        this.behandlingsresultatRepository = repositoryProvider.getBehandlingsresultatRepository();
        this.henleggBehandlingTjeneste = henleggBehandlingTjeneste;
        this.kabalTjeneste = kabalTjeneste;
        this.behandlingskontrollTjeneste = behandlingskontrollTjeneste;
        this.behandlingProsesseringTjeneste = behandlingProsesseringTjeneste;
        this.behandlendeEnhetTjeneste = behandlendeEnhetTjeneste;
    }

    @Override
    protected void prosesser(ProsessTaskData prosessTaskData, Long behandlingId) {
        var hendelsetype = Optional.ofNullable(prosessTaskData.getPropertyValue(HENDELSETYPE_KEY))
            .map(KabalHendelse.BehandlingEventType::valueOf)
            .orElseThrow(() -> new IllegalStateException("Utviklerfeil: Mottatt ikke-støtte kabalisme"));
        var ref = Optional.ofNullable(prosessTaskData.getPropertyValue(KABALREF_KEY))
            .orElseThrow(() -> new IllegalStateException("Utviklerfeil: Mangler kabalreferanse"));
        if (KabalHendelse.BehandlingEventType.KLAGEBEHANDLING_AVSLUTTET.equals(hendelsetype)) {
            klageAvsluttet(prosessTaskData, behandlingId, ref);
        } else if (KabalHendelse.BehandlingEventType.BEHANDLING_FEILREGISTRERT.equals(hendelsetype)) {
            henleggFeilopprettet(behandlingId, ref);
        } else {
            annenHendelse(prosessTaskData, behandlingId);
        }
    }

    private void klageAvsluttet(ProsessTaskData prosessTaskData, Long behandlingId, String ref) {
        var utfall = Optional.ofNullable(prosessTaskData.getPropertyValue(UTFALL_KEY))
            .map(KabalUtfall::valueOf).orElseThrow(() -> new IllegalStateException("Utviklerfeil: Kabal-klage avsluttet men mangler utfall"));
        var lås = behandlingRepository.taSkriveLås(behandlingId);
        var klageBehandling = behandlingRepository.hentBehandling(behandlingId);
        kabalTjeneste.settKabalReferanse(klageBehandling, ref);
        if (!UTEN_VURDERING.contains(utfall)) {
            kabalTjeneste.lagreKlageUtfallFraKabal(klageBehandling, lås, utfall);
        }
        if (HENLEGGELSE.contains(utfall)) {
            henleggBehandling(klageBehandling, lås, BehandlingResultatType.HENLAGT_KLAGE_TRUKKET);
        } else if (KabalUtfall.RETUR.equals(utfall)) {
            // Knoteri siden behandling tilbakeføres og deretter kanskje skal til Kabal på nytt. Avbrutt er viktig. Gjennomgå retur-semantikk på nytt.
            klageBehandling.getÅpentAksjonspunktMedDefinisjonOptional(AksjonspunktDefinisjon.AUTO_VENT_PÅ_KABAL_KLAGE)
                .ifPresent(a -> {
                    var kontekst = behandlingskontrollTjeneste.initBehandlingskontroll(klageBehandling, lås);
                    behandlingskontrollTjeneste.settAutopunktTilAvbrutt(kontekst, klageBehandling, a);
                });
            if (klageBehandling.isBehandlingPåVent()) { // Autopunkt
                behandlingProsesseringTjeneste.taBehandlingAvVent(klageBehandling);
            }
            kabalTjeneste.fjerneKabalFlagg(klageBehandling);
            behandlingProsesseringTjeneste.reposisjonerBehandlingTilbakeTil(klageBehandling, lås, BehandlingStegType.KLAGE_NFP);
            endreAnsvarligEnhetTilNFPVedTilbakeføringOgLagreHistorikkinnslag(klageBehandling);
            behandlingProsesseringTjeneste.opprettTasksForFortsettBehandling(klageBehandling);
        } else {
            if (klageBehandling.isBehandlingPåVent()) { // Autopunkt
                behandlingProsesseringTjeneste.taBehandlingAvVent(klageBehandling);
            }
            behandlingProsesseringTjeneste.opprettTasksForFortsettBehandling(klageBehandling);
        }
        Optional.ofNullable(prosessTaskData.getPropertyValue(JOURNALPOST_KEY))
            .map(JournalpostId::new)
            .ifPresent(j -> kabalTjeneste.lagHistorikkinnslagForBrevSendt(klageBehandling, j));
    }

    private void annenHendelse(ProsessTaskData prosessTaskData, Long behandlingId) {
        var kabalUtfall = Optional.ofNullable(prosessTaskData.getPropertyValue(UTFALL_KEY))
            .map(KabalUtfall::valueOf)
            .orElseThrow(() -> new IllegalStateException("Utviklerfeil: Kabal anke mm avsluttet men mangler utfall"));
        var behandling = behandlingRepository.hentBehandling(behandlingId);
        var journalpostId = Optional.ofNullable(prosessTaskData.getPropertyValue(JOURNALPOST_KEY)).map(JournalpostId::new);
        if (KabalUtfall.RETUR.equals(kabalUtfall)) {
            throw new IllegalStateException("KABAL sender ankeutfall RETUR sak " + behandling.getSaksnummer().getVerdi());
        }
        kabalTjeneste.opprettHistorikkinnslagAnkerelatert(behandling, kabalUtfall, journalpostId);
    }

    private void henleggFeilopprettet(Long behandlingId, String ref) {
        var behandling = behandlingRepository.hentBehandling(behandlingId);
        var lås = behandlingRepository.taSkriveLås(behandling);
        kabalTjeneste.settKabalReferanse(behandling, ref);
        henleggBehandling(behandling, lås, BehandlingResultatType.HENLAGT_FEILOPPRETTET);
    }

    private void endreAnsvarligEnhetTilNFPVedTilbakeføringOgLagreHistorikkinnslag(Behandling behandling) {
        if (behandling.getBehandlendeEnhet() != null && !BehandlendeEnhetTjeneste.getKlageInstans()
            .enhetId()
            .equals(behandling.getBehandlendeEnhet())) {
            return;
        }
        var tilEnhet = behandlendeEnhetTjeneste.finnBehandlendeEnhetFor(behandling.getFagsak());
        behandlendeEnhetTjeneste.oppdaterBehandlendeEnhet(behandling, tilEnhet, HistorikkAktør.VEDTAKSLØSNINGEN, "");
    }

    private void henleggBehandling(Behandling behandling, BehandlingLås lås, BehandlingResultatType behandlingResultatType) {
        if (erIkkeHenlagt(behandling)) {
            henleggBehandlingTjeneste.henleggBehandlingTeknisk(behandling, lås, behandlingResultatType, null);
        }
    }

    private boolean erIkkeHenlagt(Behandling behandling) {
        return behandlingsresultatRepository.hentHvisEksisterer(behandling.getId()).filter(Behandlingsresultat::isBehandlingHenlagt).isEmpty();
    }
}
