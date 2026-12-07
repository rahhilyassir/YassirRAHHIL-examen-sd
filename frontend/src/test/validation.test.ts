import { describe, expect, it } from "vitest";
import { isValidMoroccanRib, ribValidationMessage, transferAmountMessage } from "../utils/validation";
import { maskRib } from "../utils/format";

describe("validation rules", () => {
  it("accepts a valid Moroccan RIB and rejects a bad checksum", () => {
    expect(isValidMoroccanRib("022780000098765432101218")).toBe(true);
    expect(ribValidationMessage("022780000098765432101218")).toBeNull();
    expect(ribValidationMessage("022780000098765432101219")).toMatch(/clé de contrôle/);
  });

  it("rejects malformed or missing RIBs", () => {
    expect(ribValidationMessage("")).toMatch(/obligatoire/);
    expect(ribValidationMessage("12345")).toMatch(/24 chiffres/);
  });

  it("enforces the strict greater-than-100 MAD rule", () => {
    expect(transferAmountMessage(100)).toMatch(/strictement supérieur/);
    expect(transferAmountMessage(100.01)).toBeNull();
    expect(transferAmountMessage(99.99)).toMatch(/strictement supérieur/);
    expect(transferAmountMessage(100.001)).toMatch(/2 décimales/);
  });

  it("masks RIBs for display", () => {
    expect(maskRib("022780000098765432101218")).toBe("•••• 1218");
    expect(maskRib(null)).toBe("—");
  });
});
