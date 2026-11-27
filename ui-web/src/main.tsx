import { render } from "preact";
import { registerSW } from "virtual:pwa-register";
import App from "./App";
import { AuthProvider, FeaturesProvider, ThemeProvider } from "./context";
import "./styles.css";

registerSW({ immediate: true });

render(
  <AuthProvider>
    <FeaturesProvider>
      <ThemeProvider>
        <App />
      </ThemeProvider>
    </FeaturesProvider>
  </AuthProvider>,
  document.getElementById("root")!,
);
