import { useState } from "react";
import { Alert, Button, Card, Form, Input, Space, Typography } from "antd";
import { BankOutlined, LockOutlined, SafetyCertificateOutlined, UserOutlined } from "@ant-design/icons";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { ApiError } from "../api/client";

interface LoginForm {
  username: string;
  password: string;
}

export function LoginPage() {
  const { isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const from = (location.state as { from?: string } | null)?.from ?? "/";

  if (isAuthenticated) {
    return <Navigate to={from} replace />;
  }

  const onFinish = async (values: LoginForm) => {
    setError(null);
    setSubmitting(true);
    try {
      await login(values.username.trim(), values.password);
      navigate(from, { replace: true });
    } catch (failure) {
      setError(
        failure instanceof ApiError
          ? failure.message
          : "Connexion impossible. Vérifiez vos identifiants.",
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="login-shell">
      <section className="login-hero" aria-label="Présentation de la banque POC">
        <div className="login-hero-content">
          <div className="login-brand">
            <span className="brand-mark large">
              <BankOutlined />
            </span>
            <div>
              <Typography.Title level={2} className="login-brand-title">
                Banque POC
              </Typography.Title>
              <Typography.Text className="login-brand-sub">
                Transfers &amp; Beneficiaries
              </Typography.Text>
            </div>
          </div>
          <Typography.Title level={1} className="login-headline">
            Pilotez vos bénéficiaires et vos virements en toute clarté.
          </Typography.Title>
          <Typography.Paragraph className="login-copy">
            Une démonstration bancaire complète : identité vérifiée, isolation par client,
            événements source de vérité et assistant en lecture seule connecté via MCP.
          </Typography.Paragraph>
          <ul className="login-features">
            <li>
              <SafetyCertificateOutlined /> Identité dérivée du JWT, jamais du navigateur
            </li>
            <li>
              <BankOutlined /> Plafond strict : montant &gt; 100 MAD
            </li>
            <li>
              <LockOutlined /> Aucune donnée d'un autre client n'est accessible
            </li>
          </ul>
          <div className="login-demo-note">
            <Typography.Text strong>Environnement de démonstration</Typography.Text>
            <Typography.Paragraph>
              Soldes, validation RIB et exécution sont simulés. Aucun règlement réel n'est effectué.
            </Typography.Paragraph>
          </div>
        </div>
      </section>

      <section className="login-panel">
        <Card className="login-card" variant="borderless">
          <Space orientation="vertical" size={4} className="login-card-heading">
            <Typography.Title level={2}>Connexion</Typography.Title>
            <Typography.Text type="secondary">
              Accédez à votre espace de démonstration.
            </Typography.Text>
          </Space>

          {error ? (
            <Alert
              type="error"
              showIcon
              closable
              onClose={() => setError(null)}
              title={error}
              className="login-error"
            />
          ) : null}

          <Form<LoginForm> layout="vertical" onFinish={onFinish} requiredMark={false} size="large">
            <Form.Item
              label="Identifiant"
              name="username"
              rules={[{ required: true, message: "L'identifiant est obligatoire." }]}
            >
              <Input
                prefix={<UserOutlined />}
                placeholder="customer"
                autoComplete="username"
                autoFocus
              />
            </Form.Item>
            <Form.Item
              label="Mot de passe"
              name="password"
              rules={[{ required: true, message: "Le mot de passe est obligatoire." }]}
            >
              <Input.Password
                prefix={<LockOutlined />}
                placeholder="Votre mot de passe"
                autoComplete="current-password"
              />
            </Form.Item>
            <Form.Item className="login-submit">
              <Button type="primary" htmlType="submit" block loading={submitting}>
                Se connecter
              </Button>
            </Form.Item>
          </Form>

          <div className="login-hint">
            <Typography.Text strong>Comptes de démonstration</Typography.Text>
            <Typography.Paragraph type="secondary">
              <code>customer</code> et <code>customer2</code> pour l'espace client,{" "}
              <code>operator</code> pour la file d'attente et le rejet. Les mots de passe sont
              définis dans le fichier <code>.env</code> local (voir README).
            </Typography.Paragraph>
          </div>
        </Card>
        <Typography.Text type="secondary" className="login-footer">
          POC local · HTTP en développement uniquement · aucune banque réelle connectée
        </Typography.Text>
      </section>
    </div>
  );
}
