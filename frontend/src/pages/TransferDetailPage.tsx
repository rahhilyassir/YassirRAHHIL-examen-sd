import { Alert, Button, Card, Descriptions, Result, Space, Spin, Timeline, Typography } from "antd";
import { ArrowLeftOutlined, ReloadOutlined, SafetyCertificateOutlined } from "@ant-design/icons";
import { useQuery } from "@tanstack/react-query";
import { useNavigate, useParams } from "react-router-dom";
import { getTransfer } from "../api/endpoints";
import { ApiErrorAlert } from "../components/ApiErrorAlert";
import { PageHeader } from "../components/PageHeader";
import { TransferStatusTag, TransferTypeTag } from "../components/StatusTags";
import { TransferActions } from "../components/transfers/TransferActions";
import { useAuth } from "../auth/AuthContext";
import { formatDateTime, formatMoney, maskRib } from "../utils/format";

export function TransferDetailPage() {
  const { transferId } = useParams<{ transferId: string }>();
  const navigate = useNavigate();
  const { hasRole } = useAuth();
  const operator = hasRole("OPERATOR") && !hasRole("CUSTOMER");

  const query = useQuery({
    queryKey: ["transfer", transferId],
    queryFn: () => getTransfer(transferId!),
    enabled: Boolean(transferId),
    retry: (failureCount, error) =>
      (error as { status?: number } | null)?.status === 404 && failureCount < 2,
    retryDelay: 700,
    refetchInterval: (current) =>
      current.state.data?.status === "PENDING" && current.state.data ? 5000 : false,
  });

  if (query.isLoading) {
    return (
      <div className="centered-state">
        <Spin size="large" />
        <Typography.Text type="secondary">Chargement du virement…</Typography.Text>
      </div>
    );
  }

  if (query.isError && !query.data) {
    const notFound = (query.error as { status?: number } | null)?.status === 404;
    return (
      <Result
        status={notFound ? "404" : "error"}
        title={notFound ? "Virement introuvable" : "Impossible de charger le virement"}
        subTitle={
          notFound
            ? "Ce virement n'existe pas ou n'appartient pas à votre profil client."
            : "Le service est peut-être momentanément indisponible."
        }
        extra={
          <Space>
            <Button onClick={() => navigate("/transfers")}>Retour aux virements</Button>
            <Button type="primary" onClick={() => query.refetch()}>
              Réessayer
            </Button>
          </Space>
        }
      />
    );
  }

  const transfer = query.data!;
  const timelineItems = [
    {
      color: "blue",
      content: (
        <div>
          <Typography.Text strong>Virement demandé</Typography.Text>
          <div>
            <Typography.Text type="secondary" className="small-text">
              {formatDateTime(transfer.requestedAt)}
            </Typography.Text>
          </div>
        </div>
      ),
    },
    ...(transfer.executedAt
      ? [
          {
            color: "green",
            content: (
              <div>
                <Typography.Text strong>Exécuté (simulation)</Typography.Text>
                <div>
                  <Typography.Text type="secondary" className="small-text">
                    {formatDateTime(transfer.executedAt)}
                  </Typography.Text>
                </div>
              </div>
            ),
          },
        ]
      : []),
    ...(transfer.canceledAt
      ? [
          {
            color: "gray",
            content: (
              <div>
                <Typography.Text strong>Annulé</Typography.Text>
                <div>
                  <Typography.Text type="secondary" className="small-text">
                    {formatDateTime(transfer.canceledAt)}
                  </Typography.Text>
                </div>
                {transfer.reason ? <Typography.Text>{transfer.reason}</Typography.Text> : null}
              </div>
            ),
          },
        ]
      : []),
    ...(transfer.rejectedAt
      ? [
          {
            color: "red",
            content: (
              <div>
                <Typography.Text strong>Rejeté</Typography.Text>
                <div>
                  <Typography.Text type="secondary" className="small-text">
                    {formatDateTime(transfer.rejectedAt)}
                  </Typography.Text>
                </div>
                {transfer.reason ? <Typography.Text>{transfer.reason}</Typography.Text> : null}
              </div>
            ),
          },
        ]
      : []),
  ];

  return (
    <div className="page-stack">
      <PageHeader
        title="Détail du virement"
        subtitle={operator ? `File opérateur · référence ${transfer.id}` : `Référence ${transfer.id}`}
        extra={
          <>
            <Button icon={<ArrowLeftOutlined />} onClick={() => navigate("/transfers")}>
              Retour
            </Button>
            <Button icon={<ReloadOutlined />} onClick={() => query.refetch()} loading={query.isFetching}>
              Actualiser
            </Button>
          </>
        }
      />

      {query.isError ? <ApiErrorAlert error={query.error} /> : null}

      <Alert
        type="info"
        showIcon
        icon={<SafetyCertificateOutlined />}
        title="Exécution simulée"
        description="Le passage à EXECUTED est un processus de démonstration. Aucun règlement réel, aucun débit de compte réel n'est effectué."
      />

      <div className="transfer-detail-grid">
        <Card className="transfer-summary-card">
          <div className="transfer-amount-block">
            <Typography.Text type="secondary">Montant</Typography.Text>
            <Typography.Title level={1}>{formatMoney(transfer.amount, transfer.currency)}</Typography.Title>
            <Space wrap>
              <TransferStatusTag status={transfer.status} />
              <TransferTypeTag type={transfer.type} />
            </Space>
          </div>
          <Descriptions column={1} size="small" className="transfer-descriptions">
            <Descriptions.Item label="Client">
              <Typography.Text copyable className="mono-text">
                {transfer.customerId}
              </Typography.Text>
            </Descriptions.Item>
            <Descriptions.Item label="Bénéficiaire">
              {transfer.beneficiaryFirstName} {transfer.beneficiaryLastName}
            </Descriptions.Item>
            <Descriptions.Item label="Compte source">
              <span className="mono-text" title={transfer.sourceAccountRib}>
                {maskRib(transfer.sourceAccountRib)}
              </span>
            </Descriptions.Item>
            <Descriptions.Item label="Description">{transfer.description}</Descriptions.Item>
            <Descriptions.Item label="Identifiant">
              <Typography.Text copyable className="mono-text">
                {transfer.id}
              </Typography.Text>
            </Descriptions.Item>
            {transfer.reason ? <Descriptions.Item label="Motif">{transfer.reason}</Descriptions.Item> : null}
          </Descriptions>
        </Card>

        <Card title="Actions" className="transfer-actions-card">
          <TransferActions
            transfer={transfer}
            onUpdated={() => {
              query.refetch();
            }}
          />
        </Card>
      </div>

      <Card title="Chronologie" className="section-card">
        <Timeline items={timelineItems} />
      </Card>
    </div>
  );
}
