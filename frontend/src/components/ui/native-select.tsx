import type { ComponentProps } from "react";
import { cn } from "@/lib/utils";
import { formControlClassName } from "./form-control";

export function NativeSelect({ className, ...props }: ComponentProps<"select">) {
  return <select data-slot="select" className={cn(formControlClassName, className)} {...props} />;
}
