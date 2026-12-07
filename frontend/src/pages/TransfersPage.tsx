import { useEffect, useState } from "react";
import { Button, Card, Select, Space, Table, Typography } from "antd";
import type { ColumnsType } from "antd/es/table";
import { PlusOutlined, ReloadOutlined } from "@ant-design/icons";
import { useQuery } from "@tanstack/react-query";
import { useLocation, useNavigate } from "react-router-dom";
import { listTransfers } from "../api/endpoints";
import type { Transfer, TransferStatus, TransferType } from "../api/types";
import { ApiErrorAlert } from "../components/ApiErrorAlert";
import { PageHeader } from "../components/PageHeader";
import { TransferStatusTag, TransferTypeTag } from "../components/StatusTags";
import { TransferFormModal } from "../components/transfers/TransferFormModal";
import { formatDateTime, formatMoney, maskRib } from "../utils/format";
import { useAuth } from "../auth/AuthContext";

export function TransfersPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { hasRole } = useAuth();
  const operator = hasRole("OPERATOR");
  const [status, setStatus] = useState<TransferStatus | undefined>(operator ? "PENDING" : undefined);
  const [type, setType] = useState<TransferType | undefined>();
  const [createOpen, setCreateOpen] = useState(false);

  useEffect(() => {
    const state = location.state as { create?: boolean } | null;
    if (!operator && state?.create) {
      setCreateOpen(true);
      navigate(location.pathname, { replace: true });
    }
  }, [location.pathname, location.state, navigate, operator]);

  const query = useQuery({
    queryKey: ["transfers", "list", status, type],
    queryFn: () => listTransfers({ status, type, limit: 100 }),
  });

  const columns: ColumnsType<Transfer> = [
    ...(operator
      ? [
          {
            title: "Client",
            dataIndex: "customerId",
            key: "customerId",
            render: (value: string) => (
              <Typography.Text copyable className="mono-text small-text">
                {value}
              </Typography.Text>
            ),
          },
        ]
      : []),
    {
      title: "Bénéficiaire",
      key: "beneficiary",
      render: (_, transfer) => (
        <div>
          <Typography.Text strong>
            {transfer.beneficiaryFirstName} {transfer.beneficiaryLastName}
          </Typography.Text>
          <div>
            <Typography.Text type="secondary" className="small-text" title={transfer.sourceAccountRib}>
              Depuis {maskRib(transfer.sourceAccountRib)}
            </Typography.Text>
          </div>
        </div>
      ),
    },
    {
      title: "Montant",
      dataIndex: "amount",
      key: "amount",
      align: "right",
      render: (amount: number, transfer) => (
        <Typography.Text strong>{formatMoney(amount, transfer.currency)}</Typography.Text>
      ),
    },
    {
      title: "Type",
      dataIndex: "type",
      key: "type",
      responsive: ["sm"],
      render: (_, transfer) => <TransferTypeTag type={transfer.type} />,
    },
    {
      title: "Statut",
      dataIndex: "status",
      key: "status",
      render: (_, transfer) => <TransferStatusTag status={transfer.status} />,
    },
    {
      title: "Description",
      dataIndex: "description",
      key: "description",
      responsive: ["lg"],
      ellipsis: true,
    },
    {
      title: "Créé le",
      dataIndex: "requestedAt",
      key: "requestedAt",
      responsive: ["md"],
      render: (value: string) => formatDateTime(value),
    },
    {
      title: "",
      key: "actions",
      align: "right",
      render: (_, transfer) => (
        <Button size="small" onClick={(event) => { event.stopPropagation(); navigate(`/transfers/${transfer.id}`); }}>
          Détails
        </Button>
      ),
    },
  ];

  return (
    <div className="page-stack">
      <PageHeader
        title={operator ? "File d'attente opérateur" : "Virements"}
        subtitle={
          operator
            ? "Contrôlez les virements en attente de décision. Vous pouvez les rejeter avec un motif."
            : "Créez, suivez et gérez vos virements en MAD."
        }
        extra={
          <>
            <Button icon={<ReloadOutlined />} onClick={() => query.refetch()} loading={query.isFetching}>
              Actualiser
            </Button>
            {!operator ? (
              <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateOpen(true)}>
                Nouveau virement
              </Button>
            ) : null}
          </>
        }
      />

      <Card className="filter-card">
        <Space wrap size="middle">
          <Select
            allowClear
            placeholder="Tous les statuts"
            value={status}
            onChange={setStatus}
            style={{ width: 190 }}
            options={[
              { value: "PENDING", label: "En attente" },
              { value: "EXECUTED", label: "Exécutés" },
              { value: "REJECTED", label: "Rejetés" },
              { value: "CANCELED", label: "Annulés" },
            ]}
          />
          <Select
            allowClear
            placeholder="Tous les types"
            value={type}
            onChange={setType}
            style={{ width: 180 }}
            options={[
              { value: "NORMAL", label: "Normal" },
              { value: "INSTANT", label: "Instantané" },
            ]}
          />
        </Space>
      </Card>

      {query.isError ? <ApiErrorAlert error={query.error} title="Chargement impossible" /> : null}

      <Card className="table-card">
        <Table<Transfer>
          rowKey="id"
          columns={columns}
          dataSource={query.data ?? []}
          loading={query.isLoading}
          pagination={{ pageSize: 10, showSizeChanger: false }}
          locale={{ emptyText: "Aucun virement ne correspond à ces filtres." }}
          scroll={{ x: 980 }}
          onRow={(transfer) => ({
            onClick: () => navigate(`/transfers/${transfer.id}`),
            style: { cursor: "pointer" },
          })}
        />
      </Card>

      <TransferFormModal
        open={!operator && createOpen}
        onClose={() => setCreateOpen(false)}
        onCreated={(transfer) => navigate(`/transfers/${transfer.id}`)}
      />
    </div>
  );
}
