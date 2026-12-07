import { useState } from "react";
import {
  Avatar,
  Button,
  Drawer,
  Grid,
  Layout,
  Menu,
  Space,
  Tag,
  Typography,
} from "antd";
import {
  BankOutlined,
  DashboardOutlined,
  LogoutOutlined,
  MenuOutlined,
  MessageOutlined,
  SafetyCertificateOutlined,
  SwapOutlined,
  TeamOutlined,
} from "@ant-design/icons";
import { Link, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

const { Header, Sider, Content, Footer } = Layout;

const navigation = [
  { key: "/", icon: <DashboardOutlined />, label: "Tableau de bord" },
  { key: "/beneficiaries", icon: <TeamOutlined />, label: "Bénéficiaires" },
  { key: "/transfers", icon: <SwapOutlined />, label: "Virements" },
  { key: "/chat", icon: <MessageOutlined />, label: "Assistant" },
];

export function AppLayout() {
  const { session, logout, hasRole } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const screens = Grid.useBreakpoint();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const isDesktop = screens.lg;

  const operatorOnly = hasRole("OPERATOR") && !hasRole("CUSTOMER");
  const activeNavigation = operatorOnly
    ? [{ key: "/transfers", icon: <SwapOutlined />, label: "File d'attente" }]
    : navigation;

  const selectedKey =
    activeNavigation
      .filter((item) => item.key !== "/")
      .find((item) => location.pathname.startsWith(item.key))?.key ?? "/";

  const menu = (
    <Menu
      theme="dark"
      mode="inline"
      selectedKeys={[selectedKey]}
      items={activeNavigation}
      onClick={({ key }) => {
        navigate(key);
        setDrawerOpen(false);
      }}
      className="app-menu"
    />
  );

  const roleTags = session?.customer.roles.map((role) => (
    <Tag key={role} color={role === "OPERATOR" ? "blue" : "cyan"} className="role-tag">
      {role === "OPERATOR" ? "Opérateur" : "Client"}
    </Tag>
  ));

  const brand = (
    <Link to="/" className="brand" aria-label="Accueil banque POC">
      <span className="brand-mark">
        <BankOutlined />
      </span>
      <span className="brand-text">
        <span className="brand-name">Banque POC</span>
        <span className="brand-sub">Transfers &amp; Beneficiaries</span>
      </span>
    </Link>
  );

  const logoutButton = (
    <Button
      type="text"
      icon={<LogoutOutlined />}
      onClick={() => {
        logout();
        navigate("/login", { replace: true });
      }}
      aria-label="Se déconnecter"
    >
      Déconnexion
    </Button>
  );

  return (
    <Layout className="app-shell">
      {isDesktop ? (
        <Sider width={248} className="app-sider" theme="dark">
          {brand}
          {menu}
          <div className="sider-security">
            <SafetyCertificateOutlined />
            <span>POC sécurisé · JWT</span>
          </div>
        </Sider>
      ) : (
        <Drawer
          open={drawerOpen}
          onClose={() => setDrawerOpen(false)}
          placement="left"
          size={264}
          className="mobile-drawer"
          styles={{ body: { padding: 0, background: "#0b1f33" } }}
          title={null}
          closable={false}
        >
          <div className="mobile-brand">{brand}</div>
          {menu}
        </Drawer>
      )}
      <Layout>
        <Header className="app-header">
          <Space size="middle" align="center">
            {!isDesktop ? (
              <Button
                type="text"
                icon={<MenuOutlined />}
                onClick={() => setDrawerOpen(true)}
                aria-label="Ouvrir le menu"
              />
            ) : null}
            <div className="header-context">
              <Typography.Text type="secondary" className="header-eyebrow">
                Espace client
              </Typography.Text>
              <Typography.Text strong>{session?.customer.displayName}</Typography.Text>
            </div>
            {roleTags}
          </Space>
          <Space size="small" align="center">
            <Avatar className="header-avatar" size={34}>
              {(session?.customer.displayName ?? "?").slice(0, 1).toUpperCase()}
            </Avatar>
            {isDesktop ? logoutButton : null}
          </Space>
        </Header>
        <Content className="app-content">
          <div className="content-inner">
            <Outlet />
          </div>
        </Content>
        <Footer className="app-footer">
          <Space orientation="vertical" size={2} align="center">
            {!isDesktop ? <div className="mobile-logout">{logoutButton}</div> : null}
            <Typography.Text type="secondary" className="footer-text">
              Banque POC · données et opérations simulées · aucun règlement réel ·{" "}
              {hasRole("OPERATOR") ? "profil opérateur" : "profil client"}
            </Typography.Text>
          </Space>
        </Footer>
      </Layout>
    </Layout>
  );
}
