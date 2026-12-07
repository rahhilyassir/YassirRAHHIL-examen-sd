import { useState } from "react";
import { App, Button, Card, Input, Select, Space, Table, Typography } from "antd";
import type { ColumnsType } from "antd/es/table";
import { PlusOutlined, ReloadOutlined, SearchOutlined } from "@ant-design/icons";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { deactivateBeneficiary, listBeneficiaries } from "../api/endpoints";
import type { Beneficiary, BeneficiaryStatus } from "../api/types";
import { ApiErrorAlert } from "../components/ApiErrorAlert";
import { PageHeader } from "../components/PageHeader";
import { BeneficiaryFormModal } from "../components/beneficiaries/BeneficiaryFormModal";
import { BeneficiaryDrawer } from "../components/beneficiaries/BeneficiaryDrawer";
import { BeneficiaryStatusTag, PersonTypeTag } from "../components/StatusTags";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { formatDateTime, maskRib } from "../utils/format";

export function BeneficiariesPage() {
  const { message, modal } = App.useApp();
  const queryClient = useQueryClient();
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState<BeneficiaryStatus | undefined>();
  const [createOpen, setCreateOpen] = useState(false);
  const [selected, setSelected] = useState<Beneficiary | null>(null);
  const debouncedSearch = useDebouncedValue(search.trim(), 300);

  const query = useQuery({
    queryKey: ["beneficiaries", debouncedSearch, status],
    queryFn: () => listBeneficiaries({ query: debouncedSearch || undefined, status }),
  });

  const deactivate = useMutation({
    mutationFn: (id: string) => deactivateBeneficiary(id),
    onSuccess: () => {
      message.success("Bénéficiaire désactivé.");
      queryClient.invalidateQueries({ queryKey: ["beneficiaries"] });
    },
    onError: (error) => {
      message.error(error instanceof Error ? error.message : "Désactivation impossible.");
    },
  });

  const confirmDeactivate = (beneficiary: Beneficiary) => {
    modal.confirm({
      title: "Désactiver ce bénéficiaire ?",
      content: "Il ne pourra plus être utilisé pour de nouveaux virements.",
      okText: "Désactiver",
      okButtonProps: { danger: true },
      cancelText: "Annuler",
      onOk: () => deactivate.mutateAsync(beneficiary.id),
    });
  };

  const columns: ColumnsType<Beneficiary> = [
    {
      title: "Bénéficiaire",
      key: "name",
      render: (_, beneficiary) => (
        <div>
          <Typography.Text strong>
            {beneficiary.firstName} {beneficiary.lastName}
          </Typography.Text>
          <div>
            <Typography.Text type="secondary" className="small-text">
              Créé le {formatDateTime(beneficiary.createdAt)}
            </Typography.Text>
          </div>
        </div>
      ),
    },
    {
      title: "RIB",
      dataIndex: "rib",
      key: "rib",
      render: (rib: string) => (
        <span className="mono-text" title={rib}>
          {maskRib(rib)}
        </span>
      ),
    },
    {
      title: "Type",
      dataIndex: "personType",
      key: "personType",
      render: (_, beneficiary) => <PersonTypeTag personType={beneficiary.personType} />,
    },
    {
      title: "Statut",
      dataIndex: "status",
      key: "status",
      render: (_, beneficiary) => <BeneficiaryStatusTag status={beneficiary.status} />,
    },
    {
      title: "Actions",
      key: "actions",
      align: "right",
      render: (_, beneficiary) => (
        <Space>
          <Button size="small" onClick={() => setSelected(beneficiary)}>
            Détails
          </Button>
          {beneficiary.status === "ACTIVE" ? (
            <Button size="small" danger onClick={() => confirmDeactivate(beneficiary)}>
              Désactiver
            </Button>
          ) : null}
        </Space>
      ),
    },
  ];

  return (
    <div className="page-stack">
      <PageHeader
        title="Bénéficiaires"
        subtitle="Gérez les destinataires autorisés de vos virements."
        extra={
          <>
            <Button icon={<ReloadOutlined />} onClick={() => query.refetch()} loading={query.isFetching}>
              Actualiser
            </Button>
            <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateOpen(true)}>
              Nouveau bénéficiaire
            </Button>
          </>
        }
      />

      <Card className="filter-card">
        <Space wrap size="middle">
          <Input
            allowClear
            prefix={<SearchOutlined />}
            placeholder="Rechercher par nom ou RIB"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            style={{ width: 300, maxWidth: "100%" }}
            aria-label="Rechercher un bénéficiaire"
          />
          <Select
            allowClear
            placeholder="Tous les statuts"
            value={status}
            onChange={setStatus}
            style={{ width: 180 }}
            options={[
              { value: "ACTIVE", label: "Actifs" },
              { value: "INACTIVE", label: "Inactifs" },
            ]}
          />
        </Space>
      </Card>

      {query.isError ? <ApiErrorAlert error={query.error} title="Chargement impossible" /> : null}

      <Card className="table-card">
        <Table<Beneficiary>
          rowKey="id"
          columns={columns}
          dataSource={query.data ?? []}
          loading={query.isLoading}
          pagination={{ pageSize: 8, showSizeChanger: false }}
          locale={{ emptyText: "Aucun bénéficiaire ne correspond à votre recherche." }}
          scroll={{ x: 780 }}
        />
      </Card>

      <BeneficiaryFormModal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onCreated={(beneficiary) => setSelected(beneficiary)}
      />
      <BeneficiaryDrawer
        beneficiary={selected}
        onClose={() => setSelected(null)}
        onChanged={() => query.refetch()}
      />
    </div>
  );
}
