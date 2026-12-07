import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  Bot,
  Camera,
  Check,
  Copy,
  MessageSquarePlus,
  Send,
  Sparkles,
  WifiOff,
  Wrench,
} from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import { Badge, Button, Card, Input, PageHeader, SlideDeckCarousel } from '../../components';
import type { SlideDeckEntry } from '../../components';
import {
  AcousticScannerModal,
  MechanicRobotMascot,
  type RobotMood,
  WearInspectorModal,
} from '../../components/ai';
import { ROUTE_PATHS } from '../../routes/paths';
import { mechanicService } from '../../services';
import { useRiderData, useToast } from '../../store';
import type { MechanicMessage, MechanicSession } from '../../types';
import { diagnoseOffline } from '../../utilities/mechanicKnowledgeBase';
import {
  analyzeFuelEconomy,
  displayBikeTitle,
  forecastComponentHealth,
  formatOdometerUnit,
} from '../../utilities/smartGarage';

const BASE_SYMPTOM_CHIPS = [
  "Starter rapid clicking / won't start",
  'Front brake feels spongy',
  'Chain slack & clacking sound',
  'Factory oil grade, PSI & torque specs',
  'Mileage dropped & engine feels choked',
];

export function MechanicPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const { activeBike, maintenance, fuelEntries, preferences } = useRiderData();
  const { showToast } = useToast();

  const [sessions, setSessions] = useState<MechanicSession[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<string | null>(null);
  const [copiedMsgId, setCopiedMsgId] = useState<string | null>(null);
  const [messages, setMessages] = useState<MechanicMessage[]>([]);
  const [isLoadingHistory, setIsLoadingHistory] = useState(false);
  const [inputText, setInputText] = useState('');
  const [isSending, setIsSending] = useState(false);
  const [offlineActive, setOfflineActive] = useState(false);

  const [wearOpen, setWearOpen] = useState(false);
  const [acousticOpen, setAcousticOpen] = useState(false);

  const bottomRef = useRef<HTMLDivElement | null>(null);
  const handledPromptRef = useRef<string | null>(null);

  const bikeTitle = displayBikeTitle(activeBike);
  const fuelReport = useMemo(
    () => analyzeFuelEconomy(fuelEntries, activeBike),
    [fuelEntries, activeBike]
  );
  const dueWarnings = useMemo(
    () => forecastComponentHealth(activeBike, maintenance).filter((f) => f.isWarning),
    [activeBike, maintenance]
  );

  const lastBotMsg = useMemo(
    () => [...messages].reverse().find((m) => m.senderRole !== 'USER'),
    [messages]
  );

  const robotMood: RobotMood = isSending
    ? 'thinking'
    : lastBotMsg?.isWarning
      ? 'warning'
      : lastBotMsg
        ? 'solved'
        : 'idle';

  const roboStatus =
    robotMood === 'thinking'
      ? 'Analyzing symptoms & bike specs...'
      : robotMood === 'warning'
        ? 'Safety warning flagged — review instructions'
        : robotMood === 'solved'
          ? 'Diagnosis ready · Ask follow-up or save reminder'
          : `${bikeTitle} workshop context active`;

  const workshopSlides = useMemo<SlideDeckEntry[]>(() => {
    const list: SlideDeckEntry[] = [];
    if (dueWarnings[0]) {
      list.push({
        id: 'robo-bill-alert',
        badge: 'Bill Forecast Alert',
        title: `${dueWarnings[0].componentName} Needs Attention`,
        subtitle: dueWarnings[0].basisDescription,
        metric: `${dueWarnings[0].healthPercent ?? 0}% Health`,
        tone: 'warning',
        icon: <AlertTriangle className="w-3.5 h-3.5" />,
        actionLabel: 'Diagnose Alert',
        onAction: () => void sendMessage(`${dueWarnings[0].componentName} overdue check`),
      });
    }
    if (fuelReport.hasAnomaly && fuelReport.suggestedSymptomPrompt) {
      list.push({
        id: 'robo-fuel-drop',
        badge: 'Mileage Anomaly',
        title: `Fuel Efficiency Dropped ${fuelReport.dropPercent}%`,
        subtitle: fuelReport.summary,
        metric: `-${fuelReport.dropPercent}%`,
        tone: 'warning',
        icon: <Bot className="w-3.5 h-3.5" />,
        actionLabel: 'Check Cause',
        onAction: () => void sendMessage(fuelReport.suggestedSymptomPrompt!),
      });
    }
    list.push(
      {
        id: 'robo-sound',
        badge: 'Acoustic FFT',
        title: 'Engine Sound & Knock Scanner',
        subtitle: 'Upload idle/rev recording or test tappet, timing chain rattle & exhaust frequencies.',
        metric: 'FFT Live',
        tone: 'cyan',
        icon: <Activity className="w-3.5 h-3.5" />,
        actionLabel: 'Open Scanner',
        onAction: () => setAcousticOpen(true),
      },
      {
        id: 'robo-wear',
        badge: 'Visual Inspector',
        title: 'Tyre, Chain & Pad Wear Check',
        subtitle: 'Inspect rubber tread, sprocket teeth, spark plug electrode & brake pad wear from photo.',
        metric: 'AI Vision',
        tone: 'orange',
        icon: <Camera className="w-3.5 h-3.5" />,
        actionLabel: 'Inspect Part',
        onAction: () => setWearOpen(true),
      },
      {
        id: 'robo-torques',
        badge: 'Factory Sheet',
        title: `${bikeTitle} Oil, PSI & Torque Reference`,
        subtitle: 'Pull manufacturer fluid grades, cold tyre pressure, chain slack & torque values.',
        metric: '53 Checks',
        tone: 'success',
        icon: <Wrench className="w-3.5 h-3.5" />,
        actionLabel: 'Fetch Specs',
        onAction: () => void sendMessage(`Factory oil grade, PSI & torque specs for ${bikeTitle}`),
      }
    );
    return list;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [dueWarnings, fuelReport, bikeTitle]);

  const quickChips = useMemo(() => {
    const chips = [...BASE_SYMPTOM_CHIPS];
    if (fuelReport.hasAnomaly && fuelReport.suggestedSymptomPrompt) {
      chips.unshift(fuelReport.suggestedSymptomPrompt);
    }
    if (dueWarnings[0]) {
      chips.unshift(`${dueWarnings[0].componentName} overdue check`);
    }
    return Array.from(new Set(chips)).slice(0, 6);
  }, [fuelReport, dueWarnings]);

  const loadMessages = useCallback(async (sessionId: string) => {
    setIsLoadingHistory(true);
    try {
      const list = await mechanicService.getMessages(sessionId);
      setMessages(Array.isArray(list) ? list : []);
    } catch {
      setMessages([]);
    } finally {
      setIsLoadingHistory(false);
    }
  }, []);

  const initSessions = useCallback(async () => {
    try {
      const list = await mechanicService.getSessions();
      const safe = Array.isArray(list) ? list : [];
      setSessions(safe);
      if (safe.length > 0) {
        setActiveSessionId(safe[0].id);
        await loadMessages(safe[0].id);
      }
      setOfflineActive(false);
    } catch {
      setOfflineActive(true);
    }
  }, [loadMessages]);

  useEffect(() => {
    void initSessions();
  }, [initSessions]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isSending]);

  async function handleNewSession() {
    const title = `Diag · ${bikeTitle}`.slice(0, 48);
    try {
      const created = await mechanicService.createSession(title);
      setSessions((prev) => [created, ...prev]);
      setActiveSessionId(created.id);
      setMessages([]);
      setOfflineActive(false);
    } catch {
      const localId = `local_${Date.now()}`;
      setSessions((prev) => [{ id: localId, title }, ...prev]);
      setActiveSessionId(localId);
      setMessages([]);
      setOfflineActive(true);
      showToast({
        type: 'info',
        title: 'Offline Mechanic Session',
        message: 'Backend unavailable; using local 16-domain Knowledge Base.',
      });
    }
  }

  const sendMessage = useCallback(
    async (rawText: string) => {
      const text = rawText.trim();
      if (!text || isSending) return;

      const targetSession = activeSessionId ?? 'offline_session';
      const userMsg: MechanicMessage = {
        id: `usr_${Date.now()}`,
        sessionId: targetSession,
        senderRole: 'USER',
        content: text,
      };
      setMessages((prev) => [...prev, userMsg]);
      setInputText('');
      setIsSending(true);

      try {
        const res = await mechanicService.sendChatMessage({
          message: text,
          motorcycleModel: bikeTitle,
          sessionId: activeSessionId && !activeSessionId.startsWith('local_') ? activeSessionId : undefined,
          odometerKm: activeBike?.odometerKm ?? 0,
        });
        setOfflineActive(false);

        if (res.sessionId && res.sessionId !== activeSessionId) {
          setActiveSessionId(res.sessionId);
          void mechanicService
            .getSessions()
            .then((s) => Array.isArray(s) && setSessions(s))
            .catch(() => {});
        }

        setMessages((prev) => [
          ...prev,
          {
            id: `ai_${Date.now()}`,
            sessionId: res.sessionId ?? targetSession,
            senderRole: 'AI',
            content: res.reply,
            isWarning: res.isWarning,
            isOffline: false,
          },
        ]);
      } catch {
        setOfflineActive(true);
        const offlineReply = diagnoseOffline(text, activeBike, maintenance, targetSession);
        setMessages((prev) => [...prev, offlineReply]);
      } finally {
        setIsSending(false);
      }
    },
    [isSending, activeSessionId, bikeTitle, activeBike, maintenance]
  );

  // Trigger query when launched with ?prompt=... from Fuel Anomaly, Wear Inspector, or Voice Assistant
  useEffect(() => {
    const queryPrompt = searchParams.get('prompt');
    if (queryPrompt && queryPrompt !== handledPromptRef.current) {
      handledPromptRef.current = queryPrompt;
      setSearchParams({}, { replace: true });
      void sendMessage(queryPrompt);
    }
  }, [searchParams, setSearchParams, sendMessage]);

  return (
    <div className="space-y-6">
      <PageHeader
        kicker="16-Domain SLM & RAG Engine"
        title="AI Mechanic Assistant"
        description={
          activeBike
            ? `Active Context: ${bikeTitle} · ${formatOdometerUnit(activeBike.odometerKm, preferences)} · FastAPI + 16-domain offline KB`
            : 'Describe motorcycle symptoms, warning lights, or ask for oil grades, tyre PSI, and torque specs.'
        }
        actions={
          <div className="flex flex-wrap items-center gap-2">
            {offlineActive && (
              <Badge tone="cyan">
                <WifiOff className="w-3 h-3" />
                Offline KB Active
              </Badge>
            )}
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<Camera className="w-3.5 h-3.5 text-cyan" />}
              onClick={() => setWearOpen(true)}
            >
              Wear Scan
            </Button>
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<Activity className="w-3.5 h-3.5 text-brand" />}
              onClick={() => setAcousticOpen(true)}
            >
              Engine Sound
            </Button>
            <Button
              variant="primary"
              size="sm"
              leftIcon={<MessageSquarePlus className="w-3.5 h-3.5" />}
              onClick={() => void handleNewSession()}
            >
              New Chat
            </Button>
          </div>
        }
      />

      {/* Robo Workshop Banner & Troubleshooting Slide Deck */}
      <div className="grid grid-cols-1 xl:grid-cols-12 gap-4 items-center">
        <Card className="xl:col-span-4 flex items-center justify-between gap-3">
          <MechanicRobotMascot mood={robotMood} size="md" statusLabel={roboStatus} />
        </Card>
        <div className="xl:col-span-8">
          <SlideDeckCarousel slides={workshopSlides} autoPlayMs={5400} />
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Session Sidebar */}
        <Card className="lg:col-span-3 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-xs font-bold uppercase tracking-wider text-ink-secondary">
              Diagnostic Sessions
            </h2>
            <Badge tone="neutral">{sessions.length}</Badge>
          </div>

          <div className="space-y-1.5 max-h-[260px] lg:max-h-[480px] overflow-y-auto pr-1">
            {sessions.length === 0 ? (
              <p className="text-xs text-ink-muted py-2">
                Send your first symptom below to start a synced diagnostic thread.
              </p>
            ) : (
              sessions.map((sess) => (
                <button
                  key={sess.id}
                  type="button"
                  onClick={() => {
                    setActiveSessionId(sess.id);
                    if (!sess.id.startsWith('local_')) void loadMessages(sess.id);
                  }}
                  className={[
                    'w-full text-left rounded-xl border px-3 py-2.5 text-xs transition-colors cursor-pointer',
                    activeSessionId === sess.id
                      ? 'border-brand bg-brand/15 text-ink-primary font-bold'
                      : 'border-subtle bg-graphite text-ink-secondary hover:bg-elevated',
                  ].join(' ')}
                >
                  <p className="truncate">{sess.title}</p>
                  {sess.updatedAt && (
                    <p className="text-[10px] text-ink-muted mt-0.5 truncate">{sess.updatedAt}</p>
                  )}
                </button>
              ))
            )}
          </div>
        </Card>

        {/* Main Chat Thread */}
        <Card className="lg:col-span-9 flex flex-col min-h-[540px] max-h-[75vh]">
          {/* Quick Symptom Chips */}
          <div className="pb-3 border-b border-subtle flex flex-wrap gap-2">
            {quickChips.map((chip) => (
              <button
                key={chip}
                type="button"
                disabled={isSending}
                onClick={() => void sendMessage(chip)}
                className="rounded-full border border-divider bg-graphite hover:border-cyan/60 hover:text-cyan px-3 py-1 text-xs text-ink-secondary transition-colors cursor-pointer disabled:opacity-50"
              >
                {chip}
              </button>
            ))}
          </div>

          {/* Messages Scroll Area */}
          <div className="flex-1 overflow-y-auto py-4 space-y-3 pr-1">
            {isLoadingHistory ? (
              <div className="space-y-3">
                <div className="h-16 rounded-xl bg-graphite animate-pulse w-3/4" />
                <div className="h-24 rounded-xl bg-graphite animate-pulse w-5/6 ml-auto" />
              </div>
            ) : messages.length === 0 ? (
              <div className="h-full flex flex-col items-center justify-center text-center px-4 py-10 space-y-3">
                <MechanicRobotMascot mood={robotMood} size="lg" />
                <div className="max-w-md space-y-1">
                  <h3 className="text-base font-bold text-ink-primary">
                    MotoBuddy Robo Workshop Ready
                  </h3>
                  <p className="text-xs text-ink-secondary leading-relaxed">
                    Ask about starting failures, brake noise, coolant overheating, oil levels, misfires, or request factory torque specs for{' '}
                    <span className="text-brand font-semibold">{bikeTitle}</span>.
                  </p>
                </div>
              </div>
            ) : (
              messages.map((msg) => {
                const isUser = msg.senderRole === 'USER';
                return (
                  <div
                    key={msg.id}
                    className={['flex', isUser ? 'justify-end' : 'justify-start'].join(' ')}
                  >
                    <div
                      className={[
                        'max-w-[90%] sm:max-w-[80%] rounded-2xl border px-4 py-3 text-sm space-y-2 transition-all duration-300 animate-fade-slide',
                        isUser
                          ? 'border-brand/60 bg-brand/15 text-ink-primary shadow-[0_6px_22px_-10px_rgba(255,107,0,0.55)]'
                          : msg.isWarning
                            ? 'border-status-danger/65 bg-surface-danger text-ink-primary shadow-[0_6px_22px_-10px_rgba(255,77,87,0.65)]'
                            : 'border-cyan/45 bg-graphite text-ink-primary shadow-[0_6px_22px_-10px_rgba(0,212,255,0.45)]',
                      ].join(' ')}
                    >
                      {!isUser && (
                        <div className="flex items-center justify-between gap-2 text-[11px]">
                          <span className="font-bold uppercase tracking-wider text-cyan flex items-center gap-1">
                            {msg.isWarning ? (
                              <AlertTriangle className="w-3.5 h-3.5 text-status-danger" />
                            ) : (
                              <Sparkles className="w-3.5 h-3.5" />
                            )}
                            MotoBuddy Mechanic
                          </span>
                          {msg.isOffline && <Badge tone="cyan">OFFLINE KB</Badge>}
                        </div>
                      )}
                      <pre className="whitespace-pre-wrap font-sans text-xs sm:text-sm leading-relaxed">
                        {msg.content}
                      </pre>
                      {!isUser && (() => {
                        const firstHeading =
                          msg.content
                            .split('\n')
                            .map((line) => line.replace(/^[*#\-\s]+/, '').trim())
                            .find((line) => line.length > 4) ?? 'AI Mechanic Inspection';
                        const reminderUrl = `${ROUTE_PATHS.serviceHistory}?prefill=${encodeURIComponent(
                          firstHeading.slice(0, 75)
                        )}&notes=${encodeURIComponent(msg.content.slice(0, 220))}&upcoming=1`;
                        return (
                          <div className="pt-2 border-t border-subtle flex flex-wrap items-center gap-2">
                            <button
                              type="button"
                              onClick={async () => {
                                try {
                                  await navigator.clipboard.writeText(msg.content);
                                  setCopiedMsgId(msg.id);
                                  setTimeout(() => setCopiedMsgId(null), 1800);
                                  showToast({
                                    type: 'success',
                                    title: 'Diagnosis copied',
                                    message: 'AI mechanic steps copied to clipboard.',
                                  });
                                } catch {
                                  showToast({
                                    type: 'error',
                                    title: 'Clipboard blocked',
                                    message: 'Browser blocked clipboard access.',
                                  });
                                }
                              }}
                              className="inline-flex items-center gap-1.5 rounded-lg border border-divider bg-carbon hover:border-cyan/60 px-2.5 py-1 text-[11px] font-semibold text-ink-secondary hover:text-ink-primary transition-colors cursor-pointer"
                            >
                              {copiedMsgId === msg.id ? (
                                <Check className="w-3 h-3 text-status-success" />
                              ) : (
                                <Copy className="w-3 h-3" />
                              )}
                              {copiedMsgId === msg.id ? 'Copied' : 'Copy Diagnosis'}
                            </button>
                            <Link
                              to={reminderUrl}
                              className="inline-flex items-center gap-1.5 rounded-lg border border-brand/40 bg-brand/10 hover:bg-brand/20 px-2.5 py-1 text-[11px] font-semibold text-brand transition-colors"
                            >
                              <Wrench className="w-3 h-3" />
                              Save as Service Reminder
                            </Link>
                          </div>
                        );
                      })()}
                    </div>
                  </div>
                );
              })
            )}
            {isSending && (
              <div className="flex justify-start">
                <div className="rounded-2xl border border-divider bg-graphite px-4 py-3 text-xs text-cyan animate-pulse">
                  Analyzing symptom &amp; bike specs...
                </div>
              </div>
            )}
            <div ref={bottomRef} />
          </div>

          {/* Composer */}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              void sendMessage(inputText);
            }}
            className="pt-3 border-t border-subtle flex gap-2.5"
          >
            <div className="flex-1">
              <Input
                placeholder={`Describe a symptom on ${bikeTitle}...`}
                value={inputText}
                onChange={(e) => setInputText(e.target.value)}
                disabled={isSending}
              />
            </div>
            <Button
              type="submit"
              variant="primary"
              isLoading={isSending}
              leftIcon={<Send className="w-4 h-4" />}
            >
              Diagnose
            </Button>
          </form>
        </Card>
      </div>

      <WearInspectorModal isOpen={wearOpen} onClose={() => setWearOpen(false)} />
      <AcousticScannerModal isOpen={acousticOpen} onClose={() => setAcousticOpen(false)} />
    </div>
  );
}
