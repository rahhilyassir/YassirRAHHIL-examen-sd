import { useEffect, useState } from "react";
import { Alert, App, Form, Input, InputNumber, Modal, Radio, Select, Space, Typography } from "antd";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { createTransfer, listBeneficiaries, listSourceAccounts, type CreateTransferInput } from "../../api/endpoints";
import type { DemoAccount, Transfer, TransferType } from "../../api/types";
import { ApiErrorAlert, applyApiFieldErrors } from "../ApiErrorAlert";
import { descriptionMessage, transferAmountMessage } from "../../utils/validation";
import { formatMoney, maskRib } from "../../utils/format";

interface FormValues {
  beneficiaryId: string;
  sourceAccountRib: string;
  amount: number;
  description: string;
  type: TransferType;
}

export function TransferFormModal({
  open,
  onClose,
  onCreated,
}: {
  open: boolean;
  onClose: () => void;
  onCreated: (transfer: Transfer, projectionAvailable: boolean) => void;
}) {
  const [form] = Form.useForm<FormValues>();
  const [error, setError] = useState<unknown>(null);
  const { message } = App.useApp();
  const queryClient = useQueryClient();

  const beneficiaries = useQuery({
    queryKey: ["beneficiaries", "active"],
    queryFn: () => listBeneficiaries({ status: "ACTIVE" }),
    enabled: open,
  });
  const accounts = useQuery({
    queryKey: ["source-accounts"],
    queryFn: listSourceAccounts,
    enabled: open,
  });

  const mutation = useMutation({
    mutationFn: (values: CreateTransferInput) => createTransfer(values),
    onSuccess: (response) => {
      message.success("Virement créé.");
      if (!response.projectionAvailable) {
        message.info("Le virement est créé ; la lecture peut prendre quelques secondes.");
      }
      queryClient.invalidateQueries({ queryKey: ["transfers"] });
      form.resetFields();
      setError(null);
      onCreated(response.transfer, response.projectionAvailable);
      onClose();
    },
    onError: (failure) => {
      setError(failure);
      applyApiFieldErrors(failure, form);
    },
  });

  useEffect(() => {
    if (!open) {
      form.resetFields();
      setError(null);
    }
  }, [open, form]);

  const submit = (values: FormValues) => {
    setError(null);
    mutation.mutate({
      beneficiaryId: values.beneficiaryId,
      sourceAccountRib: values.sourceAccountRib,
      amount: Number(values.amount),
      description: values.description.trim(),
      type: values.type,
    });
  };

  const noActiveBeneficiaries =
    beneficiaries.isSuccess && (beneficiaries.data ?? []).length === 0;

  return (
    <Modal
      title="Nouveau virement"
      open={open}
      onCancel={onClose}
      onOk={() => form.submit()}
      okText="Créer le virement"
      cancelText="Annuler"
      confirmLoading={mutation.isPending}
      okButtonProps={{ disabled: noActiveBeneficiaries }}
      width={620}
      destroyOnHidden
      forceRender
    >
      <Alert
        type="warning"
        showIcon
        title="Virement de démonstration"
        description="La vérification du solde et l'exécution sont simulées. Aucun règlement réel n'est effectué."
        className="form-alert"
      />

      {noActiveBeneficiaries ? (
        <Alert
          type="info"
          showIcon
          title="Aucun bénéficiaire actif"
          description="Créez ou réactivez un bénéficiaire avant de préparer un virement."
          className="form-alert"
        />
      ) : null}

      <Form<FormValues>
        form={form}
        layout="vertical"
        onFinish={submit}
        initialValues={{ type: "NORMAL" }}
        requiredMark={false}
      >
        <Form.Item
          label="Bénéficiaire"
          name="beneficiaryId"
          rules={[{ required: true, message: "Sélectionnez un bénéficiaire." }]}
        >
          <Select
            showSearch
            optionFilterProp="label"
            loading={beneficiaries.isLoading}
            placeholder="Choisir un bénéficiaire actif"
            options={(beneficiaries.data ?? []).map((beneficiary) => ({
              value: beneficiary.id,
              label: `${beneficiary.firstName} ${beneficiary.lastName} · ${maskRib(beneficiary.rib)}`,
            }))}
          />
        </Form.Item>

        <Form.Item
          label="Compte source"
          name="sourceAccountRib"
          rules={[{ required: true, message: "Sélectionnez un compte source." }]}
        >
          <Select
            loading={accounts.isLoading}
            placeholder="Choisir un compte simulé"
            options={(accounts.data ?? []).map((account: DemoAccount) => ({
              value: account.rib,
              label: `${account.label} · ${maskRib(account.rib)} · ${formatMoney(
                account.simulatedBalance,
                account.currency,
              )}`,
            }))}
          />
        </Form.Item>

        <div className="form-grid two-columns">
          <Form.Item
            label="Montant (MAD)"
            name="amount"
            extra="Doit être strictement supérieur à 100,00 MAD."
            validateTrigger={["onBlur", "onSubmit"]}
            rules={[
              {
                validator: (_, value: number | null) => {
                  const problem = transferAmountMessage(value);
                  return problem ? Promise.reject(new Error(problem)) : Promise.resolve();
                },
              },
            ]}
          >
            <InputNumber
              min={0}
              step={50}
              precision={2}
              style={{ width: "100%" }}
              placeholder="150.00"
              decimalSeparator=","
            />
          </Form.Item>
          <Form.Item
            label="Type"
            name="type"
            rules={[{ required: true, message: "Le type de virement est obligatoire." }]}
          >
            <Radio.Group optionType="button" buttonStyle="solid">
              <Radio.Button value="NORMAL">Normal</Radio.Button>
              <Radio.Button value="INSTANT">Instantané</Radio.Button>
            </Radio.Group>
          </Form.Item>
        </div>

        <Form.Item
          label="Description"
          name="description"
          validateTrigger={["onBlur", "onSubmit"]}
          rules={[
            {
              validator: (_, value: string) => {
                const problem = descriptionMessage(value ?? "");
                return problem ? Promise.reject(new Error(problem)) : Promise.resolve();
              },
            },
          ]}
        >
          <Input.TextArea
            rows={3}
            maxLength={255}
            showCount
            placeholder="Loyer de décembre"
          />
        </Form.Item>

        {error ? <ApiErrorAlert error={error} title="Création du virement impossible" /> : null}
        <Space orientation="vertical" size={2}>
          <Typography.Text type="secondary" className="small-text">
            Une clé d'idempotence est envoyée automatiquement pour éviter les doublons en cas de
            nouvelle tentative.
          </Typography.Text>
        </Space>
      </Form>
    </Modal>
  );
}
