import { App, Button, Descriptions, Drawer, Space, Typography } from "antd";
import { StopOutlined } from "@ant-design/icons";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { deactivateBeneficiary } from "../../api/endpoints";
import type { Beneficiary } from "../../api/types";
import { BeneficiaryStatusTag, PersonTypeTag } from "../StatusTags";
import { formatDateTime, maskRib } from "../../utils/format";
import { ApiErrorAlert } from "../ApiErrorAlert";

export function BeneficiaryDrawer({
  beneficiary,
  onClose,
  onChanged,
}: {
  beneficiary: Beneficiary | null;
  onClose: () => void;
  onChanged: () => void;
}) {
  const { message, modal } = App.useApp();
  const queryClient = useQueryClient();
  const [error, setError] = useState<unknown>(null);

  const mutation = useMutation({
    mutationFn: (id: string) => deactivateBeneficiary(id),
    onSuccess: () => {
      message.success("Bénéficiaire désactivé.");
      queryClient.invalidateQueries({ queryKey: ["beneficiaries"] });
      setError(null);
      onChanged();
      onClose();
    },
    onError: (failure) => setError(failure),
  });

  const confirmDeactivate = () => {
    if (!beneficiary) return;
    modal.confirm({
      title: "Désactiver ce bénéficiaire ?",
      content:
        "Il ne pourra plus être utilisé pour de nouveaux virements. L'historique reste conservé.",
      okText: "Désactiver",
      okButtonProps: { danger: true },
      cancelText: "Annuler",
      onOk: () => mutation.mutateAsync(beneficiary.id),
    });
  };

  return (
    <Drawer
      open={Boolean(beneficiary)}
      onClose={onClose}
      size={520}
      title={beneficiary ? `${beneficiary.firstName} ${beneficiary.lastName}` : "Bénéficiaire"}
      extra={
        beneficiary?.status === "ACTIVE" ? (
          <Button danger icon={<StopOutlined />} loading={mutation.isPending} onClick={confirmDeactivate}>
            Désactiver
          </Button>
        ) : null
      }
    >
      {beneficiary ? (
        <Space orientation="vertical" size="large" style={{ width: "100%" }}>
          <Descriptions column={1} bordered size="small">
            <Descriptions.Item label="Identifiant">
              <Typography.Text copyable className="mono-text">
                {beneficiary.id}
              </Typography.Text>
            </Descriptions.Item>
            <Descriptions.Item label="Statut">
              <BeneficiaryStatusTag status={beneficiary.status} />
            </Descriptions.Item>
            <Descriptions.Item label="Type de personne">
              <PersonTypeTag personType={beneficiary.personType} />
            </Descriptions.Item>
            <Descriptions.Item label="RIB">
              <span className="mono-text" title={beneficiary.rib}>
                {maskRib(beneficiary.rib)}
              </span>
            </Descriptions.Item>
            <Descriptions.Item label="Créé le">{formatDateTime(beneficiary.createdAt)}</Descriptions.Item>
            <Descriptions.Item label="Mis à jour">{formatDateTime(beneficiary.updatedAt)}</Descriptions.Item>
          </Descriptions>
          {error ? <ApiErrorAlert error={error} title="Désactivation impossible" /> : null}
          <Typography.Paragraph type="secondary" className="small-text">
            Ce bénéficiaire appartient uniquement à votre profil client. Les contrôles d'accès sont
            appliqués par le serveur.
          </Typography.Paragraph>
        </Space>
      ) : null}
    </Drawer>
  );
}
