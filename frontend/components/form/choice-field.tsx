import { cn } from "@/lib/utils";

type Option = { value: string; title: string; text: string };
type Props = React.ComponentProps<"input"> & { legend: string; options: Option[] };

/** Radio buttons shown as cards. Pass the props of react-hook-form's register(). */
export function ChoiceField({ legend, options, className, ...props }: Props) {
  return (
    <fieldset className={cn("flex flex-col gap-2", className)}>
      <legend className="mb-2 text-sm font-medium">{legend}</legend>
      <div className="grid gap-3 @md/field-group:grid-cols-2">
        {options.map(({ value, title, text }) => (
          <label
            key={value}
            className="flex cursor-pointer flex-col gap-1 rounded-xl border p-4 transition-colors hover:bg-foreground/5 has-checked:border-gold has-checked:bg-gold/10 has-focus-visible:ring-3 has-focus-visible:ring-ring/50"
          >
            <span className="flex items-center gap-2.5 font-medium">
              <input type="radio" value={value} className="size-4 accent-gold outline-none" {...props} />
              {title}
            </span>
            <span className="text-sm text-muted-foreground">{text}</span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}
