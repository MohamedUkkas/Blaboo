export const BRAND = {
  appName: (import.meta.env.VITE_APP_NAME as string | undefined)?.trim() || "Blaboo",
  tagline: "Let it blab.",
  description: "A fun place where thoughts turn into conversations.",
  deepLinkScheme: "blaboo",
  deepLinkHost: "u",
  maxMessageLength: 300,
  usernameMinLength: 3,
  usernameMaxLength: 20,
  cooldownMs: 10_000,
};

export function buildDeepLink(username: string): string {
  return `${BRAND.deepLinkScheme}://${BRAND.deepLinkHost}/${encodeURIComponent(username.toLowerCase())}`;
}

export interface AvatarPreset {
  id: string;
  label: string;
  glyph: string;
  start: string;
  end: string;
}

export const AVATAR_PRESETS: AvatarPreset[] = [
  { id: "electric", label: "Spark", glyph: "✦", start: "#5B3FE0", end: "#9C6BFF" },
  { id: "coral", label: "Heart", glyph: "♡", start: "#FF5C8A", end: "#FF9A76" },
  { id: "mint", label: "Leaf", glyph: "❋", start: "#1CC598", end: "#5CE1E6" },
  { id: "sunset", label: "Sun", glyph: "☀", start: "#FF7A45", end: "#FFD15C" },
  { id: "sky", label: "Cloud", glyph: "☁", start: "#3DA5FF", end: "#8C74FF" },
  { id: "night", label: "Moon", glyph: "☾", start: "#2B2244", end: "#5B3FE0" },
  { id: "berry", label: "Star", glyph: "★", start: "#C23BE8", end: "#FF5C8A" },
  { id: "peach", label: "Bolt", glyph: "⚡", start: "#FF9F43", end: "#FF6B81" },
];

export function avatarPresetById(id?: string): AvatarPreset {
  return AVATAR_PRESETS.find((p) => p.id === id) ?? AVATAR_PRESETS[0];
}

export const THEME_GRADIENTS: Record<string, string> = {
  ELECTRIC: "linear-gradient(135deg, #5B3FE0 0%, #8C4FFF 55%, #FF5C8A 100%)",
  CORAL: "linear-gradient(135deg, #FF5C8A 0%, #FF7A45 100%)",
  MINT: "linear-gradient(135deg, #16A884 0%, #3DA5FF 100%)",
  SUNSET: "linear-gradient(135deg, #FF7A45 0%, #FF5C8A 60%, #8C4FFF 100%)",
};

export function cardGradientForTheme(themeId?: string): string {
  if (!themeId) return THEME_GRADIENTS.ELECTRIC;
  return THEME_GRADIENTS[themeId.toUpperCase()] ?? THEME_GRADIENTS.ELECTRIC;
}

export interface PromptSuggestion {
  id: string;
  category: string;
  text: string;
}

export const CURATED_PROMPTS: PromptSuggestion[] = [
  { id: "f1", category: "Friendship", text: "What's your favorite memory we made together this year?" },
  { id: "f2", category: "Friendship", text: "Describe me in exactly three words!" },
  { id: "fun1", category: "Fun", text: "What song has been living rent-free in your head all week?" },
  { id: "fun3", category: "Fun", text: "Drop your most controversial food opinion." },
  { id: "fun4", category: "Fun", text: "What movie could you rewatch 100 times without getting bored?" },
  { id: "fun5", category: "Fun", text: "Coffee, matcha, boba, or iced tea — pick one forever." },
  { id: "p1", category: "Personal", text: "What's a small habit that made your life way better?" },
  { id: "p2", category: "Personal", text: "What's a goal you're quietly working toward right now?" },
  { id: "r1", category: "Random", text: "Would you rather have a rewind button or a pause button for life?" },
  { id: "r4", category: "Random", text: "What's a totally useless talent you're weirdly proud of?" },
  { id: "rel1", category: "Vibes", text: "What's the cutest non-cheesy green flag?" },
  { id: "fn1", category: "Funny", text: "What's the most chaotic autocorrect text you've ever sent?" },
  { id: "fn5", category: "Funny", text: "If animals could talk, which one would be the rudest?" },
  { id: "d1", category: "Deep", text: "What advice would you whisper to yourself three years ago?" },
  { id: "d4", category: "Deep", text: "What's one question you wish people asked you more often?" },
  { id: "d5", category: "Deep", text: "What does a genuinely good day look like for you?" },
];

const USERNAME_REGEX = /^[a-zA-Z0-9_]+$/;
const URL_REGEX = /(https?:\/\/|www\.|[a-z0-9-]+\.(com|net|org|io|app|gg|xyz|co|me)\/)/i;
const REPEATED_CHAR_REGEX = /(.)\1{7,}/;

const SELF_HARM_TERMS = [
  "kill myself",
  "end my life",
  "want to die",
  "self harm",
  "hurt myself",
  "suicide",
  "no reason to live",
];

const THREAT_TERMS = [
  "kill you",
  "i will find you",
  "hurt you",
  "dox you",
  "swat you",
  "i know where you live",
  "beat you up",
];

const HARASSMENT_TERMS = [
  "loser",
  "idiot",
  "stupid",
  "ugly",
  "pathetic",
  "shut up",
  "worthless",
  "trash",
  "hate you",
  "creep",
  "nobody likes you",
  "go away",
];

export type UsernameCheck =
  | { valid: true; normalized: string; lower: string }
  | { valid: false; message: string };

export function validateUsername(raw: string): UsernameCheck {
  const cleaned = raw.trim().replace(/^@+/, "");
  if (cleaned.length < BRAND.usernameMinLength) {
    return { valid: false, message: `Handles need at least ${BRAND.usernameMinLength} characters.` };
  }
  if (cleaned.length > BRAND.usernameMaxLength) {
    return { valid: false, message: `Keep handles under ${BRAND.usernameMaxLength + 1} characters.` };
  }
  if (!USERNAME_REGEX.test(cleaned)) {
    return { valid: false, message: "Only letters, numbers, and underscores are allowed." };
  }
  return { valid: true, normalized: cleaned, lower: cleaned.toLowerCase() };
}

export function sanitizeText(raw: string): string {
  return raw
    .replace(/\r\n/g, "\n")
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, "")
    .replace(/ {3,}/g, "  ")
    .trim();
}

export type ModerationStatus = "CLEAN" | "FLAGGED";

export interface ModerationResult {
  status: ModerationStatus;
  blocked: boolean;
  selfHarmDetected: boolean;
  threatDetected: boolean;
  spamDetected: boolean;
  linkDetected: boolean;
  reason?: string;
}

export function assessMessage(
  rawContent: string,
  filterSensitive: boolean,
  blockLinks: boolean,
  lastSentText?: string | null,
): ModerationResult {
  const clean = sanitizeText(rawContent);
  const lower = clean.toLowerCase();

  const selfHarm = SELF_HARM_TERMS.some((term) => lower.includes(term));
  const threat = THREAT_TERMS.some((term) => lower.includes(term));
  const harassment = HARASSMENT_TERMS.some((term) => lower.includes(term));
  const hasLink = URL_REGEX.test(clean);
  const isRepeatSpam =
    Boolean(lastSentText) && lastSentText!.trim().toLowerCase() === lower;
  const isCharSpam = REPEATED_CHAR_REGEX.test(clean);

  if (selfHarm) {
    return {
      status: "FLAGGED",
      blocked: true,
      selfHarmDetected: true,
      threatDetected: false,
      spamDetected: false,
      linkDetected: hasLink,
      reason: "It looks like you or someone you know may need support right now.",
    };
  }
  if (threat) {
    return {
      status: "FLAGGED",
      blocked: true,
      selfHarmDetected: false,
      threatDetected: true,
      spamDetected: false,
      linkDetected: hasLink,
      reason: `Threats or intimidation are not allowed on ${BRAND.appName}.`,
    };
  }
  if (isRepeatSpam || isCharSpam) {
    return {
      status: "FLAGGED",
      blocked: true,
      selfHarmDetected: false,
      threatDetected: false,
      spamDetected: true,
      linkDetected: hasLink,
      reason: "Please avoid sending duplicate or spammy drops.",
    };
  }
  if (blockLinks && hasLink) {
    return {
      status: "FLAGGED",
      blocked: true,
      selfHarmDetected: false,
      threatDetected: false,
      spamDetected: false,
      linkDetected: true,
      reason: "Links are turned off for this drop box to help prevent spam.",
    };
  }
  if (filterSensitive && harassment) {
    return {
      status: "FLAGGED",
      blocked: false,
      selfHarmDetected: false,
      threatDetected: false,
      spamDetected: false,
      linkDetected: hasLink,
      reason: "Sensitive wording will be held gently in their filtered inbox.",
    };
  }

  return {
    status: "CLEAN",
    blocked: false,
    selfHarmDetected: false,
    threatDetected: false,
    spamDetected: false,
    linkDetected: hasLink,
  };
}

const COOLDOWN_KEY = "blaboo_last_sent_at";
const LAST_TEXT_KEY = "blaboo_last_sent_text";

export function getRemainingCooldownSeconds(): number {
  try {
    const raw = window.localStorage.getItem(COOLDOWN_KEY);
    if (!raw) return 0;
    const last = Number(raw);
    if (!Number.isFinite(last) || last <= 0) return 0;
    const elapsed = Date.now() - last;
    return elapsed >= BRAND.cooldownMs ? 0 : Math.ceil((BRAND.cooldownMs - elapsed) / 1000);
  } catch {
    return 0;
  }
}

export function getLastSentText(): string | null {
  try {
    return window.localStorage.getItem(LAST_TEXT_KEY);
  } catch {
    return null;
  }
}

export function recordSentLocally(content: string): void {
  try {
    window.localStorage.setItem(COOLDOWN_KEY, String(Date.now()));
    window.localStorage.setItem(LAST_TEXT_KEY, content);
  } catch {
    // Ignore storage quota or private-mode restrictions
  }
}
