'use client';

import { forwardRef, useId, type InputHTMLAttributes } from 'react';
import { cn } from '../lib/cn';

export type CheckboxProps = Omit<InputHTMLAttributes<HTMLInputElement>, 'type'> & {
  label: string;
  description?: string;
};

/** Labelled checkbox (team members, skills, filters). */
export const Checkbox = forwardRef<HTMLInputElement, CheckboxProps>(
  ({ label, description, className, id, ...props }, ref) => {
    const generated = useId();
    const inputId = id ?? generated;
    return (
      <div className={cn('flex items-start gap-2', className)}>
        <input
          ref={ref}
          id={inputId}
          type="checkbox"
          className="mt-0.5 h-4 w-4 rounded-sm border border-border-strong text-primary focus:ring-2 focus:ring-border-focus"
          {...props}
        />
        <label htmlFor={inputId} className="text-sm text-fg">
          {label}
          {description ? <span className="block text-xs text-fg-muted">{description}</span> : null}
        </label>
      </div>
    );
  },
);
Checkbox.displayName = 'Checkbox';

/** Fieldset grouping for checkboxes with an accessible legend. */
export function CheckboxGroup({ legend, children }: { legend: string; children: React.ReactNode }) {
  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="mb-1 text-sm font-medium text-fg">{legend}</legend>
      {children}
    </fieldset>
  );
}
