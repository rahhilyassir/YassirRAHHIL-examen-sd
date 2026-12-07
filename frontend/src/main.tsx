import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { App as AntApp, ConfigProvider } from "antd";
import frFR from "antd/locale/fr_FR";
import dayjs from "dayjs";
import "dayjs/locale/fr";
import App from "./App";
import { AuthProvider } from "./auth/AuthContext";
import "./styles.css";

dayjs.locale("fr");

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 10_000,
      retry: 1,
      refetchOnWindowFocus: false,
    },
    mutations: {
      retry: 0,
    },
  },
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <ConfigProvider
      locale={frFR}
      theme={{
        token: {
          colorPrimary: "#0f766e",
          colorInfo: "#0f766e",
          colorSuccess: "#15803d",
          colorWarning: "#b45309",
          colorError: "#b91c1c",
          borderRadius: 10,
          fontFamily:
            "'Inter', 'Segoe UI', system-ui, -apple-system, 'Helvetica Neue', Arial, sans-serif",
          colorTextBase: "#14213d",
          colorBgLayout: "#f4f7fa",
        },
        components: {
          Layout: {
            headerBg: "#ffffff",
            siderBg: "#0b1f33",
            footerBg: "#f4f7fa",
          },
          Menu: {
            darkItemBg: "#0b1f33",
            darkItemSelectedBg: "#153b57",
            darkItemHoverBg: "#12314a",
          },
          Table: {
            headerBg: "#f6f9fb",
          },
          Card: {
            borderRadiusLG: 14,
          },
        },
      }}
    >
      <AntApp>
        <QueryClientProvider client={queryClient}>
          <BrowserRouter>
            <AuthProvider>
              <App />
            </AuthProvider>
          </BrowserRouter>
        </QueryClientProvider>
      </AntApp>
    </ConfigProvider>
  </StrictMode>,
);
