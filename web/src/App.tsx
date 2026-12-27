import { useEffect, useMemo, useState, type FormEvent } from "react";
import {
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  Copy,
  Dice5,
  ExternalLink,
  HeartHandshake,
  Instagram,
  Lock,
  MessageCircleHeart,
  PauseCircle,
  Send,
  ShieldCheck,
  Sparkles,
  UserX,
} from "lucide-react";
import {
  assessMessage,
  avatarPresetById,
  BRAND,
  buildDeepLink,
  cardGradientForTheme,
  CURATED_PROMPTS,
  getLastSentText,
  getRemainingCooldownSeconds,
  recordSentLocally,
  sanitizeText,
  validateUsername,
} from "./config";
import {
  fetchPublicProfile,
  friendlyFirebaseError,
  isFirebaseConfigured,
  requestInstagramCorrelation,
  sendAnonymousDrop,
  type InstagramCorrelationResponse,
  type PublicProfile,
} from "./firebase";

type Route =
  | { page: "home" }
  | { page: "drop"; username: string }
  | { page: "ig_callback" }
  | { page: "privacy" }
  | { page: "safety" };

function parseRoute(pathname: string): Route {
  const clean = pathname.replace(/\/+$/, "") || "/";
  if (clean === "/privacy") return { page: "privacy" };
  if (clean === "/safety") return { page: "safety" };
  if (clean === "/instagram-connected") return { page: "ig_callback" };
  const match = clean.match(/^\/u\/([^/]+)$/);
  if (match) {
    return { page: "drop", username: decodeURIComponent(match[1]) };
  }
  return { page: "home" };
}

export default function App() {
  const [route, setRoute] = useState<Route>(() => parseRoute(window.location.pathname));

  useEffect(() => {
    const onPopState = () => setRoute(parseRoute(window.location.pathname));
    window.addEventListener("popstate", onPopState);
    return () => window.removeEventListener("popstate", onPopState);
  }, []);

  useEffect(() => {
    if (route.page === "drop") {
      document.title = `Ask @${route.username} · ${BRAND.appName}`;
    } else if (route.page === "privacy") {
      document.title = `Privacy · ${BRAND.appName}`;
    } else if (route.page === "safety") {
      document.title = `Safety · ${BRAND.appName}`;
    } else {
      document.title = `${BRAND.appName} — ${BRAND.tagline}`;
    }
  }, [route]);

  const navigate = (to: string) => {
    if (window.location.pathname !== to) {
      window.history.pushState({}, "", to);
    }
    setRoute(parseRoute(to));
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  return (
    <div className="page-shell">
      <div className={route.page === "drop" ? "container-narrow" : "container"}>
        <header className="site-header">
          <a
            href="/"
            className="brand-link"
            onClick={(e) => {
              e.preventDefault();
              navigate("/");
            }}
          >
            <span className="brand-mark" aria-hidden="true">
              <Sparkles size={18} strokeWidth={2.5} />
            </span>
            <span>{BRAND.appName}</span>
          </a>

          {route.page === "drop" ? (
            <a
              href={buildDeepLink(route.username)}
              className="header-pill"
              title="Open this profile in the Blaboo Android app"
            >
              <span>Open in app</span>
              <ExternalLink size={14} />
            </a>
          ) : (
            <button
              type="button"
              className="header-pill"
              onClick={() => navigate("/safety")}
            >
              <ShieldCheck size={15} />
              <span>Safety</span>
            </button>
          )}
        </header>
      </div>

      <main>
        {route.page === "home" && <HomeView onOpenHandle={(u) => navigate(`/u/${encodeURIComponent(u)}`)} />}
        {route.page === "drop" && (
          <DropView username={route.username} onBack={() => navigate("/")} />
        )}
        {route.page === "ig_callback" && <InstagramCallbackView onBack={() => navigate("/")} />}
        {route.page === "privacy" && <PrivacyView onBack={() => navigate("/")} />}
        {route.page === "safety" && <SafetyView onBack={() => navigate("/")} />}
      </main>

      <div className={route.page === "drop" ? "container-narrow" : "container"}>
        <footer className="site-footer">
          <span>
            © {new Date().getFullYear()} {BRAND.appName} · {BRAND.tagline}
          </span>
          <nav className="footer-links" aria-label="Footer navigation">
            <a
              href="/safety"
              onClick={(e) => {
                e.preventDefault();
                navigate("/safety");
              }}
            >
              Safety
            </a>
            <a
              href="/privacy"
              onClick={(e) => {
                e.preventDefault();
                navigate("/privacy");
              }}
            >
              Privacy
            </a>
          </nav>
        </footer>
      </div>
    </div>
  );
}

function HomeView({ onOpenHandle }: { onOpenHandle: (usernameLower: string) => void }) {
  const [handle, setHandle] = useState("");
  const [error, setError] = useState<string | null>(null);

  const onSubmit = (e: FormEvent) => {
    e.preventDefault();
    const check = validateUsername(handle);
    if (!check.valid) {
      setError(check.message);
      return;
    }
    setError(null);
    onOpenHandle(check.lower);
  };

  return (
    <div className="container">
      <section className="hero-grid">
        <div>
          <span className="eyebrow">
            <Sparkles size={14} /> Anonymous Q&amp;A for Stories &amp; DMs
          </span>
          <h1 className="hero-title">
            Where thoughts turn into{" "}
            <span className="gradient-text">conversations.</span>
          </h1>
          <p className="hero-subtitle">
            {BRAND.description} Open any friend&apos;s {BRAND.appName} link from Instagram Stories
            or WhatsApp and let it blab — no account or app download required.
          </p>

          <form className="finder-form" onSubmit={onSubmit} noValidate>
            <label className="finder-input-wrap" aria-label="Friend's username">
              <span className="finder-at">@</span>
              <input
                className="finder-input"
                type="text"
                value={handle}
                onChange={(e) => {
                  setHandle(e.target.value.replace(/\s+/g, "").replace(/^@+/, ""));
                  if (error) setError(null);
                }}
                placeholder="Enter a @handle"
                autoComplete="off"
                autoCapitalize="none"
                spellCheck={false}
              />
            </label>
            <button type="submit" className="btn-primary">
              <span>Drop a note</span>
              <Send size={16} />
            </button>
          </form>
          {error && <p className="inline-error">{error}</p>}
        </div>

        <aside className="gradient-card" aria-label="Example anonymous Q&A card">
          <div className="card-inner">
            <div className="profile-row">
              <div
                className="avatar-circle"
                style={{ background: "linear-gradient(135deg, #FF5C8A, #FF9A76)" }}
                aria-hidden="true"
              >
                ✦
              </div>
              <div>
                <p className="profile-name">Sample Drop Card</p>
                <span className="profile-handle">@your_handle</span>
              </div>
            </div>
            <div className="preview-bubble">
              “What song has been living rent-free in your head all week?”
            </div>
            <div className="preview-reply">
              Still stuck on that late-night synth track from Friday — send more recs!
            </div>
            <div className="trust-line">
              <Lock size={14} /> Zero sender identity saved
            </div>
          </div>
        </aside>
      </section>

      <section className="section-block" aria-labelledby="how-heading">
        <h2 id="how-heading" className="section-title">
          How it works
        </h2>
        <div className="feature-grid">
          <article className="surface-card">
            <div className="icon-badge">
              <Sparkles size={20} />
            </div>
            <h3>1. Share your link</h3>
            <p>
              Paste your personal <code>/u/yourhandle</code> link into an Instagram Story Link
              Sticker, bio, or group chat.
            </p>
          </article>
          <article className="surface-card">
            <div className="icon-badge coral">
              <MessageCircleHeart size={20} />
            </div>
            <h3>2. Get anonymous drops</h3>
            <p>
              Friends write right inside their browser — no signup needed — and messages land
              privately in your {BRAND.appName} app inbox.
            </p>
          </article>
          <article className="surface-card">
            <div className="icon-badge mint">
              <ShieldCheck size={20} />
            </div>
            <h3>3. Safety built in</h3>
            <p>
              Automated tone checks, link blocking, send cooldowns, and instant inbox pause keep
              your space kind and spam-free.
            </p>
          </article>
        </div>
      </section>
    </div>
  );
}

function DropView({ username, onBack }: { username: string; onBack: () => void }) {
  const [status, setStatus] = useState<"loading" | "ready" | "not_found" | "error">("loading");
  const [profile, setProfile] = useState<PublicProfile | null>(null);
  const [loadError, setLoadError] = useState<string>("");

  const [sendMode, setSendMode] = useState<"anonymous" | "instagram">("anonymous");
  const [correlation, setCorrelation] = useState<InstagramCorrelationResponse | null>(null);
  const [corrLoading, setCorrLoading] = useState(false);
  const [corrError, setCorrError] = useState<string | null>(null);
  const [copiedCode, setCopiedCode] = useState(false);

  const [message, setMessage] = useState("");
  const [promptTag, setPromptTag] = useState("");
  const [sending, setSending] = useState(false);
  const [sent, setSent] = useState(false);
  const [sendError, setSendError] = useState<string | null>(null);
  const [softWarning, setSoftWarning] = useState<string | null>(null);
  const [showCrisisModal, setShowCrisisModal] = useState(false);
  const [cooldown, setCooldown] = useState<number>(() => getRemainingCooldownSeconds());

  const quickPrompts = useMemo(() => CURATED_PROMPTS.slice(0, 6), []);

  useEffect(() => {
    let active = true;
    const check = validateUsername(username);
    if (!check.valid) {
      setStatus("not_found");
      return;
    }
    if (!isFirebaseConfigured) {
      setStatus("error");
      setLoadError(
        "Firebase environment variables are not configured on this deployment yet. Follow web/README.md to connect Vercel to your database.",
      );
      return;
    }

    setStatus("loading");
    setSent(false);
    setSendError(null);
    setSoftWarning(null);
    setMessage("");
    setSendMode("anonymous");
    setCorrelation(null);
    setCorrError(null);
    setCopiedCode(false);

    fetchPublicProfile(check.lower)
      .then((found) => {
        if (!active) return;
        if (!found) {
          setStatus("not_found");
        } else {
          setProfile(found);
          setStatus("ready");
        }
      })
      .catch((err) => {
        if (!active) return;
        setLoadError(friendlyFirebaseError(err));
        setStatus("error");
      });

    return () => {
      active = false;
    };
  }, [username]);

  useEffect(() => {
    if (cooldown <= 0) return;
    const id = window.setInterval(() => {
      setCooldown(getRemainingCooldownSeconds());
    }, 500);
    return () => window.clearInterval(id);
  }, [cooldown]);

  const shufflePrompt = () => {
    const pick = CURATED_PROMPTS[Math.floor(Math.random() * CURATED_PROMPTS.length)];
    setMessage(pick.text.slice(0, BRAND.maxMessageLength));
    setPromptTag(pick.category);
    setSendError(null);
    setSoftWarning(null);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!profile || sending) return;

    const remaining = getRemainingCooldownSeconds();
    if (remaining > 0) {
      setCooldown(remaining);
      setSendError(`Easy there! Wait ${remaining}s before sending another drop.`);
      return;
    }

    const clean = sanitizeText(message);
    if (!clean) {
      setSendError("Write a quick question or note before sending.");
      return;
    }
    if (clean.length > BRAND.maxMessageLength) {
      setSendError(`Please keep drops under ${BRAND.maxMessageLength} characters.`);
      return;
    }

    const assessment = assessMessage(
      clean,
      profile.filterSensitive,
      true,
      getLastSentText(),
    );

    if (assessment.selfHarmDetected) {
      setShowCrisisModal(true);
      return;
    }
    if (assessment.blocked) {
      setSendError(assessment.reason ?? "This message cannot be sent.");
      return;
    }

    setSending(true);
    setSendError(null);
    setSoftWarning(assessment.status === "FLAGGED" ? assessment.reason ?? null : null);

    try {
      await sendAnonymousDrop({
        recipient: profile,
        content: clean,
        promptTag,
        moderationStatus: assessment.status,
      });
      recordSentLocally(clean);
      setCooldown(getRemainingCooldownSeconds());
      setMessage("");
      setPromptTag("");
      setSent(true);
    } catch (err) {
      setSendError(friendlyFirebaseError(err));
    } finally {
      setSending(false);
    }
  };

  if (status === "loading") {
    return (
      <div className="container-narrow">
        <div className="state-card">
          <div className="spinner" aria-label="Loading profile" />
          <p>Loading @{username}…</p>
        </div>
      </div>
    );
  }

  if (status === "not_found") {
    return (
      <div className="container-narrow">
        <div className="state-card">
          <UserX size={38} />
          <h1>Drop box not found</h1>
          <p>
            We couldn&apos;t find an active profile for <strong>@{username}</strong>. Double-check
            the handle and try again.
          </p>
          <button type="button" className="btn-secondary" onClick={onBack}>
            <ArrowLeft size={16} /> Back home
          </button>
        </div>
      </div>
    );
  }

  if (status === "error" || !profile) {
    return (
      <div className="container-narrow">
        <div className="state-card">
          <AlertTriangle size={38} />
          <h1>Couldn&apos;t open this link</h1>
          <p>{loadError || "Please try refreshing the page in a moment."}</p>
          <button type="button" className="btn-secondary" onClick={onBack}>
            <ArrowLeft size={16} /> Back home
          </button>
        </div>
      </div>
    );
  }

  const avatar = avatarPresetById(profile.avatarPreset);
  const gradient = cardGradientForTheme(profile.themeId);

  return (
    <div className="container-narrow">
      <section className="gradient-card" style={{ background: gradient }}>
        <div className="card-inner">
          <div className="profile-row">
            <div
              className="avatar-circle"
              style={{
                background: `linear-gradient(135deg, ${avatar.start}, ${avatar.end})`,
              }}
              aria-hidden="true"
            >
              {avatar.glyph}
            </div>
            <div>
              <h1 className="profile-name">{profile.displayName}</h1>
              <span className="profile-handle">@{profile.username}</span>
            </div>
          </div>

          {(profile.promptText || profile.bio) && (
            <p className="prompt-headline">{profile.promptText || profile.bio}</p>
          )}

          {!profile.acceptingMessages && sendMode === "anonymous" ? (
            <div className="success-panel">
              <PauseCircle size={40} color="#5B3FE0" />
              <h2>Inbox paused</h2>
              <p>
                @{profile.username} isn&apos;t accepting new anonymous drops right now. Check back
                later!
              </p>
              <div className="success-actions">
                <button type="button" className="btn-secondary" onClick={onBack}>
                  <ArrowLeft size={15} /> Go back
                </button>
              </div>
            </div>
          ) : (
            <>
              <div className="mode-tabs" role="tablist" aria-label="Choose message mode">
                <button
                  type="button"
                  role="tab"
                  aria-selected={sendMode === "anonymous"}
                  className={`mode-tab ${sendMode === "anonymous" ? "active" : ""}`}
                  onClick={() => setSendMode("anonymous")}
                >
                  <Lock size={15} />
                  <span>Anonymous</span>
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={sendMode === "instagram"}
                  className={`mode-tab ${sendMode === "instagram" ? "active" : ""}`}
                  onClick={() => {
                    setSendMode("instagram");
                    if (
                      profile.instagramConnected &&
                      profile.instagramUsername &&
                      !correlation &&
                      !corrLoading
                    ) {
                      setCorrLoading(true);
                      setCorrError(null);
                      requestInstagramCorrelation(profile.usernameLower, promptTag)
                        .then((data) => setCorrelation(data))
                        .catch((err) =>
                          setCorrError(err instanceof Error ? err.message : "Could not generate code."),
                        )
                        .finally(() => setCorrLoading(false));
                    }
                  }}
                >
                  <Instagram size={15} />
                  <span>Send with IG</span>
                </button>
              </div>

              {sendMode === "instagram" ? (
                <div className="ig-panel" role="tabpanel" aria-label="Send with Instagram">
                  {profile.instagramConnected && profile.instagramUsername ? (
                    <>
                      <h2>Send directly via Instagram</h2>
                      <p>
                        Message <strong>@{profile.instagramUsername}</strong> on Instagram. When
                        you send a DM through Instagram, Meta provides your verified Instagram
                        username to the recipient inside their {BRAND.appName} inbox.
                      </p>
                      {corrLoading ? (
                        <div style={{ display: "flex", alignItems: "center", gap: 8, fontSize: "0.9rem" }}>
                          <span className="spinner" style={{ color: "#5B3FE0" }} />
                          <span>Generating your Blaboo reference code…</span>
                        </div>
                      ) : correlation ? (
                        <>
                          <div className="ig-code-box">
                            <div>
                              <div style={{ fontSize: "0.72rem", fontWeight: 700, color: "#665D7C" }}>
                                Optional reference code (paste in your DM)
                              </div>
                              <div className="ig-code-value">{correlation.code}</div>
                            </div>
                            <button
                              type="button"
                              className="btn-secondary"
                              style={{ minHeight: 38, padding: "0 12px" }}
                              onClick={() => {
                                navigator.clipboard?.writeText(correlation.code).then(() => {
                                  setCopiedCode(true);
                                  window.setTimeout(() => setCopiedCode(false), 2000);
                                });
                              }}
                            >
                              <Copy size={14} />
                              <span>{copiedCode ? "Copied" : "Copy"}</span>
                            </button>
                          </div>
                          <p style={{ fontSize: "0.82rem" }}>
                            Include <strong>{correlation.code}</strong> in your DM so{" "}
                            {profile.displayName} knows it came from their {BRAND.appName} link.
                          </p>
                        </>
                      ) : (
                        corrError && (
                          <div className="notice-banner surface-error">
                            <AlertTriangle size={16} style={{ flexShrink: 0, marginTop: 1 }} />
                            <span>{corrError}</span>
                          </div>
                        )
                      )}
                      <a
                        href={`https://ig.me/m/${encodeURIComponent(profile.instagramUsername)}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="btn-ig"
                      >
                        <Instagram size={18} />
                        <span>Open Instagram DM</span>
                        <ExternalLink size={15} />
                      </a>
                      <p style={{ fontSize: "0.78rem", textAlign: "center" }}>
                        Anonymous website notes never share your Instagram handle. Only DMs you send
                        inside Instagram include Meta-verified identity.
                      </p>
                    </>
                  ) : (
                    <>
                      <h2>Instagram DM not connected</h2>
                      <p>
                        @{profile.username} hasn&apos;t connected an Instagram Professional account
                        to {BRAND.appName} yet. You can still send an anonymous message right here!
                      </p>
                      <button
                        type="button"
                        className="btn-primary"
                        onClick={() => setSendMode("anonymous")}
                      >
                        <Lock size={16} />
                        <span>Switch to Anonymous Message</span>
                      </button>
                    </>
                  )}
                </div>
              ) : sent ? (
            <div className="success-panel" role="status" aria-live="polite">
              <CheckCircle2 size={44} color="#19A974" />
              <h2>Drop delivered!</h2>
              <p>
                Your anonymous note is now waiting privately inside @{profile.username}&apos;s{" "}
                {BRAND.appName} inbox.
              </p>
              {softWarning && (
                <div className="notice-banner warning" style={{ textAlign: "left" }}>
                  <AlertTriangle size={16} style={{ flexShrink: 0, marginTop: 2 }} />
                  <span>{softWarning}</span>
                </div>
              )}
              <div className="success-actions">
                <button
                  type="button"
                  className="btn-primary"
                  onClick={() => {
                    setSent(false);
                    setSoftWarning(null);
                    setSendError(null);
                  }}
                >
                  Send another
                </button>
                <a href={buildDeepLink(profile.username)} className="btn-secondary">
                  Open in app <ExternalLink size={14} />
                </a>
              </div>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="card-inner">
              <div className="composer-box">
                <textarea
                  className="composer-textarea"
                  value={message}
                  maxLength={BRAND.maxMessageLength}
                  onChange={(e) => {
                    setMessage(e.target.value);
                    if (sendError) setSendError(null);
                  }}
                  placeholder={`Send @${profile.username} something honest, funny, or kind…`}
                  aria-label={`Anonymous message for @${profile.username}`}
                />
                <div className="composer-meta">
                  <button type="button" className="dice-btn" onClick={shufflePrompt}>
                    <Dice5 size={15} />
                    Random prompt
                  </button>
                  <span>
                    {message.length}/{BRAND.maxMessageLength}
                  </span>
                </div>
              </div>

              <div className="chip-row" aria-label="Prompt suggestions">
                {quickPrompts.map((p) => (
                  <button
                    key={p.id}
                    type="button"
                    className="prompt-chip"
                    onClick={() => {
                      setMessage(p.text.slice(0, BRAND.maxMessageLength));
                      setPromptTag(p.category);
                      setSendError(null);
                    }}
                  >
                    <Sparkles size={13} />
                    <span>{p.category}</span>
                  </button>
                ))}
              </div>

              {sendError && (
                <div className="notice-banner error" role="alert">
                  <AlertTriangle size={17} style={{ flexShrink: 0, marginTop: 1 }} />
                  <span>{sendError}</span>
                </div>
              )}

              <button
                type="submit"
                className="btn-dark"
                disabled={sending || cooldown > 0 || message.trim().length === 0}
              >
                {sending ? (
                  <>
                    <span className="spinner" aria-hidden="true" />
                    <span>Sending…</span>
                  </>
                ) : cooldown > 0 ? (
                  <span>Wait {cooldown}s to send again</span>
                ) : (
                  <>
                    <Send size={17} />
                    <span>Send anonymously</span>
                  </>
                )}
              </button>

              <div className="trust-line">
                <Lock size={14} />
                <span>No login · Zero sender identity saved · Safety filters active</span>
              </div>
            </form>
              )}
            </>
          )}
        </div>
      </section>

      {showCrisisModal && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="support-title">
          <div className="modal-card">
            <HeartHandshake size={32} color="#FF5C8A" />
            <h2 id="support-title">You&apos;re not alone</h2>
            <p>
              It looks like this message mentions self-harm. We didn&apos;t send it so everyone
              stays safe — if you or someone you know is struggling, free confidential support is
              available 24/7.
            </p>
            <div className="helpline-box">
              • US &amp; Canada: Call or text <strong>988</strong>
              <br />
              • UK: Call <strong>111</strong> (NHS mental health)
              <br />• International: Visit <strong>findahelpline.com</strong>
            </div>
            <button
              type="button"
              className="btn-primary"
              onClick={() => setShowCrisisModal(false)}
            >
              Close
            </button>
          </div>
        </div>
      )}
    </div>
  );
}

function PrivacyView({ onBack }: { onBack: () => void }) {
  return (
    <div className="container-narrow">
      <article className="info-doc">
        <h1>Privacy at {BRAND.appName}</h1>
        <p>
          Sending an anonymous note through {BRAND.appName} requires no account, no email, and no
          phone number.
        </p>
        <h2>What we store when you drop a note</h2>
        <ul>
          <li>Your message text (up to {BRAND.maxMessageLength} characters) and optional prompt tag.</li>
          <li>Moderation status (clean or flagged for sensitive wording).</li>
          <li>Timestamp so the recipient can sort their inbox.</li>
        </ul>
        <h2>What we never store</h2>
        <ul>
          <li>No sender user ID, email address, or profile info is saved with anonymous drops.</li>
          <li>Notifications never include your raw message text on lock screens.</li>
          <li>Private inbox reads are restricted strictly to the recipient&apos;s verified account.</li>
        </ul>
        <div style={{ marginTop: 8 }}>
          <button type="button" className="btn-secondary" onClick={onBack}>
            <ArrowLeft size={16} /> Back home
          </button>
        </div>
      </article>
    </div>
  );
}

function SafetyView({ onBack }: { onBack: () => void }) {
  return (
    <div className="container-narrow">
      <article className="info-doc">
        <h1>Safety &amp; Guidelines</h1>
        <p>
          {BRAND.appName} is built for fun, honest Q&amp;A — never harassment, threats, or spam.
        </p>
        <ul>
          <li>Threats, intimidation, and self-harm content are blocked before delivery.</li>
          <li>External links and repeated spam messages are automatically stopped.</li>
          <li>Recipients can filter sensitive wording, report abusive notes, or pause their inbox anytime.</li>
          <li>If you or a friend need urgent help, call or text 988 (US/Canada) or visit findahelpline.com.</li>
        </ul>
        <div style={{ marginTop: 8 }}>
          <button type="button" className="btn-secondary" onClick={onBack}>
            <ArrowLeft size={16} /> Back home
          </button>
        </div>
      </article>
    </div>
  );
}

function InstagramCallbackView({ onBack }: { onBack: () => void }) {
  const params = new URLSearchParams(window.location.search);
  const status = params.get("status") || "error";
  const detail = params.get("detail") || "";
  const isConnected = status === "connected";

  return (
    <div className="container-narrow">
      <div className="state-card">
        {isConnected ? (
          <CheckCircle2 size={44} color="#19A974" />
        ) : (
          <AlertTriangle size={40} color="#E53955" />
        )}
        <h1>{isConnected ? "Instagram connected!" : "Instagram connection incomplete"}</h1>
        <p>
          {isConnected
            ? detail
              ? `Your Instagram Professional account @${detail} is now linked to ${BRAND.appName}. Return to the app to view status and incoming DMs.`
              : `Your Instagram Professional account is linked to ${BRAND.appName}.`
            : detail || "Authorization was cancelled or could not be completed. Please retry from Blaboo Settings."}
        </p>
        <button type="button" className="btn-primary" onClick={onBack}>
          Back to {BRAND.appName}
        </button>
      </div>
    </div>
  );
}

