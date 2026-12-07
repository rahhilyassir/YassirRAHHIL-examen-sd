import { Alert, Button, Card, Col, Row, Skeleton, Statistic, Table, Tag, Typography } from "antd";
import type { ColumnsType } from "antd/es/table";
import {
  ArrowRightOutlined,
  BankOutlined,
  MessageOutlined,
  PlusOutlined,
  SafetyCertificateOutlined,
  TeamOutlined,
  SwapOutlined,
} from "@ant-design/icons";
import { useQuery } from "@tanstack/react-query";
import { Navigate, useNavigate } from "react-router-dom";
import { listBeneficiaries, listSourceAccounts, listTransfers } from "../api/endpoints";
import type { Transfer } from "../api/types";
import { useAuth } from "../auth/AuthContext";
import { PageHeader } from "../components/PageHeader";
import { ApiErrorAlert } from "../components/ApiErrorAlert";
import { TransferStatusTag } from "../components/StatusTags";
import { formatDateTime, formatMoney, maskRib } from "../utils/format";

export function DashboardPage() {
  const { hasRole } = useAuth();
  if (hasRole("OPERATOR") && !hasRole("CUSTOMER")) {
    return <Navigate to="/transfers" replace />;
  }
  return <CustomerDashboard />;
}

function CustomerDashboard() {
  const navigate = useNavigate();
  const accounts = useQuery({ queryKey: ["source-accounts"], queryFn: listSourceAccounts });
  const beneficiaries = useQuery({ queryKey: ["beneficiaries", "dashboard"], queryFn: () => listBeneficiaries() });
  const transfers = useQuery({ queryKey: ["transfers", "recent"], queryFn: () => listTransfers({ limit: 5 }) });

  const simulatedBalance = (accounts.data ?? []).reduce((total, account) => total + account.simulatedBalance, 0);
  const pendingCount = (transfers.data ?? []).filter((transfer) => transfer.status === "PENDING").length;

  const columns: ColumnsType<Transfer> = [
    {
      title: "Bénéficiaire",
      key: "beneficiary",
      render: (_, transfer) => `${transfer.beneficiaryFirstName} ${transfer.beneficiaryLastName}`,
    },
    {
      title: "Compte source",
      dataIndex: "sourceAccountRib",
      key: "source",
      responsive: ["md"],
      render: (rib: string) => <span title={rib}>{maskRib(rib)}</span>,
    },
    {
      title: "Montant",
      dataIndex: "amount",
      key: "amount",
      align: "right",
      render: (amount: number, transfer) => formatMoney(amount, transfer.currency),
    },
    {
      title: "Statut",
      dataIndex: "status",
      key: "status",
      render: (_, transfer) => <TransferStatusTag status={transfer.status} />,
    },
    {
      title: "Date",
      dataIndex: "requestedAt",
      key: "requestedAt",
      responsive: ["md"],
      render: (value: string) => formatDateTime(value),
    },
  ];

  return (
    <div className="page-stack">
      <PageHeader
        title="Tableau de bord"
        subtitle="Vue synthétique de votre espace bancaire de démonstration."
        extra={
          <>
            <Button icon={<PlusOutlined />} onClick={() => navigate("/transfers", { state: { create: true } })}>
              Nouveau virement
            </Button>
            <Button type="primary" icon={<TeamOutlined />} onClick={() => navigate("/beneficiaries")}>
              Bénéficiaires
            </Button>
          </>
        }
      />

      <Alert
        type="info"
        showIcon
        icon={<SafetyCertificateOutlined />}
        title="Environnement POC"
        description="Les soldes affichés sont simulés et les virements sont exécutés par un processus de démonstration. Aucun mouvement bancaire réel n'a lieu."
      />

      <Row gutter={[16, 16]}>
        <Col xs={24} sm={12} xl={6}>
          <Card className="metric-card">
            <Statistic
              title="Comptes sources simulés"
              value={accounts.data?.length ?? 0}
              prefix={<BankOutlined />}
              loading={accounts.isLoading}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} xl={6}>
          <Card className="metric-card">
            <Statistic
              title="Solde simulé cumulé"
              value={simulatedBalance}
              precision={2}
              suffix="MAD"
              loading={accounts.isLoading}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} xl={6}>
          <Card className="metric-card">
            <Statistic
              title="Virements en attente"
              value={pendingCount}
              suffix={`/ ${transfers.data?.length ?? 0}`}
              prefix={<SwapOutlined />}
              loading={transfers.isLoading}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} xl={6}>
          <Card className="metric-card">
            <Statistic
              title="Bénéficiaires"
              value={beneficiaries.data?.length ?? 0}
              prefix={<TeamOutlined />}
              loading={beneficiaries.isLoading}
            />
          </Card>
        </Col>
      </Row>

      <Row gutter={[16, 16]}>
        <Col xs={24} xl={16}>
          <Card
            title="Virements récents"
            extra={
              <Button type="link" onClick={() => navigate("/transfers")} icon={<ArrowRightOutlined />}>
                Tout voir
              </Button>
            }
            className="section-card"
          >
            {transfers.isError ? <ApiErrorAlert error={transfers.error} /> : null}
            {transfers.isLoading ? (
              <Skeleton active paragraph={{ rows: 4 }} />
            ) : (
              <Table<Transfer>
                rowKey="id"
                columns={columns}
                dataSource={transfers.data ?? []}
                pagination={false}
                size="middle"
                locale={{ emptyText: "Aucun virement pour le moment." }}
                onRow={(transfer) => ({
                  onClick: () => navigate(`/transfers/${transfer.id}`),
                  style: { cursor: "pointer" },
                })}
              />
            )}
          </Card>
        </Col>
        <Col xs={24} xl={8}>
          <Card title="Comptes simulés" className="section-card">
            {accounts.isError ? <ApiErrorAlert error={accounts.error} /> : null}
            {accounts.isLoading ? (
              <Skeleton active paragraph={{ rows: 3 }} />
            ) : (
              <div className="account-list">
                {(accounts.data ?? []).map((account) => (
                  <div className="account-row" key={account.rib}>
                    <div>
                      <Typography.Text strong>{account.label}</Typography.Text>
                      <div>
                        <Typography.Text type="secondary" className="small-text" title={account.rib}>
                          {maskRib(account.rib)}
                        </Typography.Text>
                      </div>
                    </div>
                    <div className="account-balance">
                      <Typography.Text strong>{formatMoney(account.simulatedBalance, account.currency)}</Typography.Text>
                      <div>
                        <Tag color="gold">Simulé</Tag>
                      </div>
                    </div>
                  </div>
                ))}
                {(accounts.data ?? []).length === 0 ? (
                  <Typography.Text type="secondary">Aucun compte de démonstration configuré.</Typography.Text>
                ) : null}
              </div>
            )}
          </Card>
          <Card title="Assistant en lecture seule" className="section-card assistant-card">
            <Typography.Paragraph>
              Posez une question sur vos bénéficiaires ou vos virements. L'assistant utilise les
              outils MCP de lecture et ne peut jamais modifier vos données.
            </Typography.Paragraph>
            <Button type="primary" ghost icon={<MessageOutlined />} onClick={() => navigate("/chat")} block>
              Ouvrir l'assistant
            </Button>
          </Card>
        </Col>
      </Row>
    </div>
  );
}
