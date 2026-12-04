package no.nav.foreldrepenger.mottak.kabal;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import no.nav.foreldrepenger.behandling.kabal.KabalHendelse;
import no.nav.foreldrepenger.behandling.kabal.KabalUtfall;
import no.nav.foreldrepenger.behandling.kabal.MottaFraKabalTask;
import no.nav.foreldrepenger.behandlingslager.behandling.Behandling;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingType;
import no.nav.foreldrepenger.behandlingslager.behandling.klage.KlageRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.repository.BehandlingRepository;
import no.nav.foreldrepenger.behandlingslager.hendelser.HendelsemottakRepository;
import no.nav.foreldrepenger.behandlingslager.kodeverk.Fagsystem;
import no.nav.foreldrepenger.konfig.KonfigVerdi;
import no.nav.foreldrepenger.produksjonsstyring.oppgavebehandling.task.OpprettOppgaveVurderKonsekvensTask;
import no.nav.vedtak.felles.integrasjon.kafka.KafkaMessageHandler;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.log.mdc.MDCOperations;
import no.nav.vedtak.mapper.json.DefaultJsonMapper;

/*
 * Dokumentasjon https://github.com/navikt/kabal-api/tree/main/docs/integrasjon
 */
@Transactional
@ActivateRequestContext
@ApplicationScoped
public class KabalHendelseHåndterer implements KafkaMessageHandler.KafkaStringMessageHandler {

    private static final Logger LOG = LoggerFactory.getLogger(KabalHendelseHåndterer.class);
    private static final String GROUP_ID = "fpsak"; // Hold konstant pga offset commit !!
    private static final String KABAL = "KABAL";

    private String topicName;
    private ProsessTaskTjeneste taskTjeneste;
    private HendelsemottakRepository mottakRepository;
    private BehandlingRepository behandlingRepository;
    private KlageRepository klageRepository;

    KabalHendelseHåndterer() {
        // CDI
    }

    @Inject
    public KabalHendelseHåndterer(@KonfigVerdi(value = "kafka.kabal.topic") String topicName,
                                  ProsessTaskTjeneste taskTjeneste,
                                  BehandlingRepository behandlingRepository,
                                  HendelsemottakRepository mottakRepository,
                                  KlageRepository klageRepository) {
        this.topicName = topicName;
        this.taskTjeneste = taskTjeneste;
        this.mottakRepository = mottakRepository;
        this.behandlingRepository = behandlingRepository;
        this.klageRepository = klageRepository;
    }

    @Override
    public void handleRecord(String key, String value) {
        KabalHendelse mottattHendelse;
        try {
            mottattHendelse = DefaultJsonMapper.fromJson(value, KabalHendelse.class);
        } catch (Exception e) {
            LOG.error("KABAL har endret kontrakt uten forvarsel melding {}", value, e);
            return;
        }
        setCallIdForHendelse(mottattHendelse);

        if (!Objects.equals(Fagsystem.FPSAK.getOffisiellKode(), mottattHendelse.kilde())) return;

        LOG.info("KABAL mottatt hendelse key={} hendelse={}", key, mottattHendelse);
        if (!mottakRepository.hendelseErNy(KABAL+mottattHendelse.eventId().toString())) {
            LOG.warn("KABAL mottatt hendelse på nytt key={} hendelse={}", key, mottattHendelse);
            return;
        }
        handleMessageInternal(mottattHendelse);
    }

    private void handleMessageInternal(KabalHendelse mottattHendelse) {
        var behandling = finnRelevantBehandling(mottattHendelse);
        if (behandling == null) {
            return;
        }
        mottakRepository.registrerMottattHendelse(KABAL+ mottattHendelse.eventId());

        var task = ProsessTaskData.forProsessTask(MottaFraKabalTask.class);
        task.setBehandling(behandling.getSaksnummer().getVerdi(), behandling.getId());
        task.setProperty(MottaFraKabalTask.HENDELSETYPE_KEY, mottattHendelse.type().name());
        task.setProperty(MottaFraKabalTask.KABALREF_KEY, mottattHendelse.kabalReferanse());

        if (!KabalHendelse.BehandlingEventType.BEHANDLING_FEILREGISTRERT.equals(mottattHendelse.type())) {
            var avsluttetDetaljer = velgAvsluttetDetaljer(mottattHendelse);
            var utfall = Optional.ofNullable(avsluttetDetaljer).map(KabalHendelse.AvsluttetDetaljer::utfall);
            utfall.ifPresent(u -> task.setProperty(MottaFraKabalTask.UTFALL_KEY, u.name()));
            Optional.ofNullable(avsluttetDetaljer).map(KabalHendelse.AvsluttetDetaljer::journalpostReferanser).orElseGet(List::of)
                .stream().findFirst()
                .ifPresent(journalpost -> task.setProperty(MottaFraKabalTask.JOURNALPOST_KEY, journalpost));
            if (!KabalHendelse.BehandlingEventType.KLAGEBEHANDLING_AVSLUTTET.equals(mottattHendelse.type())) {
                opprettVurderKonsekvens(behandling, utfall);
            }
        }
        taskTjeneste.lagre(task);
    }

    private KabalHendelse.AvsluttetDetaljer velgAvsluttetDetaljer(KabalHendelse mottattHendelse) {
        var detaljer = mottattHendelse.detaljer();
        return switch (mottattHendelse.type()) {
            case KLAGEBEHANDLING_AVSLUTTET -> detaljer.klagebehandlingAvsluttet();
            case ANKEBEHANDLING_AVSLUTTET -> detaljer.ankebehandlingAvsluttet();
            case BEHANDLING_FEILREGISTRERT -> null;
            case BEHANDLING_ETTER_TRYGDERETTEN_OPPHEVET_AVSLUTTET -> detaljer.behandlingEtterTrygderettenOpphevetAvsluttet();
            case OMGJOERINGSKRAVBEHANDLING_AVSLUTTET -> detaljer.omgjoeringskravbehandlingAvsluttet();
            case GJENOPPTAKSBEHANDLING_AVSLUTTET -> detaljer.gjenopptaksbehandlingAvsluttet();
        };
    }

    private Behandling finnRelevantBehandling(KabalHendelse mottattHendelse) {
        // Hendelse skal ha en kildereferanse som skal gi en behandling (fortrinnsvis underliggende klage)
        UUID kildeReferanse;
        try {
            kildeReferanse = UUID.fromString(mottattHendelse.kildeReferanse());
        } catch (IllegalArgumentException e) {
            LOG.warn("KABAL mottatt hendelse med ugyldig kildereferanse (ikke UUID) hendelse={}", mottattHendelse, e);
            return null;
        }
        var behandling = behandlingRepository.hentBehandlingHvisFinnes(kildeReferanse).orElse(null);
        if (behandling == null) {
            LOG.warn("KABAL har sendt hendelse med ukjent kildeReferanse hendelse={}", mottattHendelse);
            return null;
        }
        // Henlagt/feilregistrert kun relevant for åpne klager. Ingen oppgave/historikk for øvrige typer
        if (KabalHendelse.BehandlingEventType.BEHANDLING_FEILREGISTRERT.equals(mottattHendelse.type())) {
            if (!KabalHendelse.BehandlingType.KLAGE.equals(mottattHendelse.detaljer().behandlingFeilregistrert().type())) {
                LOG.info("KABAL henlagt anke/omgjøringskrav/gjenopptaksbegjæring hendelse={}", mottattHendelse);
                return null;
            }
            if (behandling.erSaksbehandlingAvsluttet()) {
                LOG.info("KABAL henlagt avsluttet klagebehandling hendelse={}", mottattHendelse);
                return null;
            }
        }
        // Sjekk om finnes matchende klage med resultat - evt ugyldig kildereferanse
        if (BehandlingType.KLAGE.equals(behandling.getType()) && klageRepository.hentKlageResultatHvisEksisterer(behandling.getId()).isEmpty()) {
            LOG.warn("KABAL mottatt hendelse for klage uten klageresultat hendelse={}", mottattHendelse);
            return null;
        }
        return behandling;
    }

    private void opprettVurderKonsekvens(Behandling behandling, Optional<KabalUtfall> utfall) {
        var sisteYtelseEnhet = behandlingRepository.hentSisteYtelsesBehandlingForFagsakId(behandling.getFagsakId())
            .map(Behandling::getBehandlendeEnhet).orElse(null);
        var utfallTekst = utfall.map(KabalUtfall::name).orElse("ukjent").replace("_", " ").toLowerCase();
        var beskrivelse = "Vedtaket er omgjort i ankebehandling med utfall: %s. Opprett en ny behandling.".formatted(utfallTekst);
        var opprettOppgave = ProsessTaskData.forProsessTask(OpprettOppgaveVurderKonsekvensTask.class);
        opprettOppgave.setProperty(OpprettOppgaveVurderKonsekvensTask.KEY_BEHANDLENDE_ENHET, sisteYtelseEnhet);
        opprettOppgave.setProperty(OpprettOppgaveVurderKonsekvensTask.KEY_BESKRIVELSE, beskrivelse);
        opprettOppgave.setProperty(OpprettOppgaveVurderKonsekvensTask.KEY_PRIORITET, OpprettOppgaveVurderKonsekvensTask.PRIORITET_HØY);
        opprettOppgave.setFagsak(behandling.getSaksnummer().getVerdi());
        taskTjeneste.lagre(opprettOppgave);
    }

    private static void setCallIdForHendelse(KabalHendelse hendelse) {
        if (hendelse.eventId() == null) {
            MDCOperations.putCallId();
        } else {
            MDCOperations.putCallId(hendelse.eventId().toString());
        }
    }

    @Override
    public String topic() {
        return topicName;
    }

    @Override
    public String groupId() {
        return GROUP_ID;
    }

    @Override
    public Optional<StrategyType> autoOffsetReset() {
        return Optional.of(StrategyType.EARLIEST); // For sikkerhets skyld - dersom lavt ferievolum
    }
}
