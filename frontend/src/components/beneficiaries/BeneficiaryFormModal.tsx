import { useEffect, useState } from "react";
import { App, Form, Input, Modal, Select } from "antd";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { createBeneficiary, type CreateBeneficiaryInput } from "../../api/endpoints";
import type { Beneficiary, PersonType } from "../../api/types";
import { ApiErrorAlert, applyApiFieldErrors } from "../ApiErrorAlert";
import { nameMessage, ribValidationMessage } from "../../utils/validation";

interface FormValues {
  firstName: string;
  lastName: string;
  rib: string;
  personType: PersonType;
}

export function BeneficiaryFormModal({
  open,
  onClose,
  onCreated,
}: {
  open: boolean;
  onClose: () => void;
  onCreated: (beneficiary: Beneficiary) => void;
}) {
  const [form] = Form.useForm<FormValues>();
  const [error, setError] = useState<unknown>(null);
  const { message } = App.useApp();
  const queryClient = useQueryClient();

  const mutation = useMutation({
    mutationFn: (values: CreateBeneficiaryInput) => createBeneficiary(values),
    onSuccess: (response) => {
      message.success("Bénéficiaire créé.");
      if (!response.projectionAvailable) {
        message.info("Le bénéficiaire est créé ; la lecture peut prendre quelques secondes.");
      }
      queryClient.invalidateQueries({ queryKey: ["beneficiaries"] });
      form.resetFields();
      setError(null);
      onCreated(response.beneficiary);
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
      firstName: values.firstName.trim(),
      lastName: values.lastName.trim(),
      rib: values.rib.trim(),
      personType: values.personType,
    });
  };

  return (
    <Modal
      title="Nouveau bénéficiaire"
      open={open}
      onCancel={onClose}
      onOk={() => form.submit()}
      okText="Créer le bénéficiaire"
      cancelText="Annuler"
      confirmLoading={mutation.isPending}
      width={560}
      destroyOnHidden
      forceRender
    >
      <Form<FormValues>
        form={form}
        layout="vertical"
        onFinish={submit}
        initialValues={{ personType: "INDIVIDUAL" }}
        requiredMark={false}
      >
        <div className="form-grid two-columns">
          <Form.Item
            label="Prénom"
            name="firstName"
            validateTrigger={["onBlur", "onSubmit"]}
            rules={[
              {
                validator: (_, value: string) => {
                  const problem = nameMessage(value ?? "", "Le prénom");
                  return problem ? Promise.reject(new Error(problem)) : Promise.resolve();
                },
              },
            ]}
          >
            <Input placeholder="Mouna" maxLength={60} autoComplete="given-name" />
          </Form.Item>
          <Form.Item
            label="Nom"
            name="lastName"
            validateTrigger={["onBlur", "onSubmit"]}
            rules={[
              {
                validator: (_, value: string) => {
                  const problem = nameMessage(value ?? "", "Le nom");
                  return problem ? Promise.reject(new Error(problem)) : Promise.resolve();
                },
              },
            ]}
          >
            <Input placeholder="Alaoui" maxLength={60} autoComplete="family-name" />
          </Form.Item>
        </div>
        <Form.Item
          label="RIB marocain"
          name="rib"
          extra="24 chiffres, clé de contrôle vérifiée côté serveur."
          validateTrigger={["onBlur", "onSubmit"]}
          rules={[
            {
              validator: (_, value: string) => {
                const problem = ribValidationMessage(value ?? "");
                return problem ? Promise.reject(new Error(problem)) : Promise.resolve();
              },
            },
          ]}
        >
          <Input
            placeholder="022780000098765432101218"
            inputMode="numeric"
            maxLength={24}
            className="mono-input"
          />
        </Form.Item>
        <Form.Item
          label="Type de personne"
          name="personType"
          rules={[{ required: true, message: "Le type de personne est obligatoire." }]}
        >
          <Select
            options={[
              { value: "INDIVIDUAL", label: "Particulier" },
              { value: "CORPORATE", label: "Entreprise" },
            ]}
          />
        </Form.Item>
        {error ? <ApiErrorAlert error={error} title="Création impossible" /> : null}
      </Form>
    </Modal>
  );
}
