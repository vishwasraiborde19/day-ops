import { createContext, type ComponentChildren } from "preact";
import { useCallback, useContext, useEffect, useMemo, useState } from "preact/hooks";
import { api, getToken, setToken, setUnauthorizedHandler, syncOffline } from "./api/client";
import type { Features, User } from "./api/types";

// ---------------------------------------------------------------- auth

interface AuthState {
  user: User | null;
  /** True until we know whether a saved session is still valid. */
  checking: boolean;
  signIn: (username: string, password: string) => Promise<void>;
  signUp: (username: string, password: string, displayName: string) => Promise<void>;
  signOut: () => void;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ComponentChildren }) {
  const [user, setUser] = useState<User | null>(null);
  const [checking, setChecking] = useState<boolean>(getToken() !== null);

  const signOut = useCallback(() => {
    setToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(signOut);
    if (!getToken()) return;
    api
      .me()
      .then((me) => {
        setUser(me);
        void syncOffline(); // send anything ticked off while the app was closed or offline
      })
      .catch(() => signOut())
      .finally(() => setChecking(false));
  }, [signOut]);

  const value = useMemo<AuthState>(
    () => ({
      user,
      checking,
      signOut,
      signIn: async (username, password) => {
        const result = await api.login(username, password);
        setToken(result.token);
        setUser(result.user);
      },
      signUp: async (username, password, displayName) => {
        const result = await api.register(username, password, displayName);
        setToken(result.token);
        setUser(result.user);
      },
    }),
    [user, checking, signOut],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth must be used inside AuthProvider");
  return value;
}

// ---------------------------------------------------------------- feature toggles

const FeaturesContext = createContext<Features>({});

export function FeaturesProvider({ children }: { children: ComponentChildren }) {
  // Until the server answers (or if it cannot), assume the core features so the app still renders.
  const [features, setFeatures] = useState<Features>({
    ai: true,
    social: true,
    timeline: true,
  });
  useEffect(() => {
    api.features().then(setFeatures).catch(() => undefined);
  }, []);
  return <FeaturesContext.Provider value={features}>{children}</FeaturesContext.Provider>;
}

export function useFeatures(): Features {
  return useContext(FeaturesContext);
}

// ---------------------------------------------------------------- theme

export type Theme = "light" | "dark";
const THEME_KEY = "dayops.theme";

interface ThemeState {
  theme: Theme;
  toggle: () => void;
}

const ThemeContext = createContext<ThemeState>({ theme: "light", toggle: () => undefined });

function systemTheme(): Theme {
  return window.matchMedia?.("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

export function ThemeProvider({ children }: { children: ComponentChildren }) {
  const [saved, setSaved] = useState<Theme | null>(() => {
    try {
      const value = localStorage.getItem(THEME_KEY);
      return value === "light" || value === "dark" ? value : null;
    } catch {
      return null;
    }
  });
  // Follow the device until the person picks one.
  const theme: Theme = saved ?? systemTheme();

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
  }, [theme]);

  const toggle = useCallback(() => {
    const next: Theme = theme === "light" ? "dark" : "light";
    setSaved(next);
    try {
      localStorage.setItem(THEME_KEY, next);
    } catch {
      /* ignore */
    }
  }, [theme]);

  const value = useMemo(() => ({ theme, toggle }), [theme, toggle]);
  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
}

export function useTheme(): ThemeState {
  return useContext(ThemeContext);
}
