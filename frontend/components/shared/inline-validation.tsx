"use client";

import { useId, useState, type FocusEvent, type FormEvent } from "react";

type Control = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement;
type Rule = {
  required?: string;
  invalid?: string;
  validate?: (value: string, form: HTMLFormElement) => string | undefined;
};

function isControl(value: EventTarget | null): value is Control {
  return value instanceof HTMLInputElement || value instanceof HTMLSelectElement || value instanceof HTMLTextAreaElement;
}

export function useInlineValidation(rules: Record<string, Rule>) {
  const id = useId();
  const [errors, setErrors] = useState<Record<string, string>>({});

  function message(control: Control, form: HTMLFormElement) {
    const rule = rules[control.name];
    if (!rule || !control.willValidate) return "";
    const { validity, value } = control;
    if (validity.valueMissing || (control.required && control.type !== "password" && !value.trim() && !validity.badInput)) {
      return rule.required || "Vui lòng điền thông tin này.";
    }
    const custom = rule.validate?.(value, form);
    if (custom || validity.valid) return custom || "";
    if (rule.invalid) return rule.invalid;
    if (control instanceof HTMLInputElement) {
      if (validity.rangeUnderflow) return `Giá trị phải từ ${control.min} trở lên.`;
      if (validity.rangeOverflow) return `Giá trị tối đa là ${control.max}.`;
      if (validity.stepMismatch) return control.step === "1" ? "Vui lòng nhập số nguyên." : "Vui lòng nhập đúng bước giá trị.";
    }
    return "Vui lòng kiểm tra lại giá trị đã nhập.";
  }

  function validate(form: HTMLFormElement) {
    const next: Record<string, string> = {};
    let first: Control | undefined;
    for (const control of Array.from(form.elements)) {
      if (!isControl(control)) continue;
      const problem = message(control, form);
      if (!problem) continue;
      first ??= control;
      next[control.name] = problem;
    }
    setErrors(next);
    first?.focus();
    return !first;
  }

  function update(event: FocusEvent<HTMLFormElement> | FormEvent<HTMLFormElement>, onlyIfInvalid: boolean) {
    const { target, currentTarget: form } = event;
    if (!isControl(target) || !rules[target.name] || (onlyIfInvalid && !errors[target.name])) return;
    const problem = message(target, form);
    setErrors((previous) => ({ ...previous, [target.name]: problem }));
  }

  return {
    formProps: {
      noValidate: true as const,
      onBlur: (event: FocusEvent<HTMLFormElement>) => {
        // Avoid shifting buttons before their click handlers run.
        if (!event.relatedTarget || event.relatedTarget instanceof HTMLButtonElement) return;
        update(event, false);
      },
      onChange: (event: FormEvent<HTMLFormElement>) => update(event, true),
    },
    validate,
    clear(...names: string[]) {
      setErrors((previous) => {
        const next = { ...previous };
        for (const name of names) delete next[name];
        return next;
      });
    },
    field(name: string, description?: string) {
      const errorId = errors[name] && `${id}-${name}`;
      return {
        name,
        "aria-invalid": Boolean(errorId) || undefined,
        "aria-describedby": [description, errorId].filter(Boolean).join(" ") || undefined,
      };
    },
    error(name: string) {
      return errors[name] ? <span id={`${id}-${name}`} className="input-error" aria-hidden="true">{errors[name]}</span> : null;
    },
  };
}
