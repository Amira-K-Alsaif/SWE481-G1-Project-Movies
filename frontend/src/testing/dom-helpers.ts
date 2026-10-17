import { ComponentFixture } from "@angular/core/testing";
import { config } from "rxjs";

/**
 * Collects the errors that a page does not handle (for example a backend
 * error with no error callback), instead of letting them crash the test run.
 * Call `stop()` in afterEach and check that nothing was collected.
 */
export function collectUnhandledErrors(): {
  errors: unknown[];
  stop: () => void;
} {
  const errors: unknown[] = [];
  const previous = config.onUnhandledError;
  config.onUnhandledError = (error) => errors.push(error);
  return { errors, stop: () => (config.onUnhandledError = previous) };
}

/** The friendly message shown when the backend fails or cannot be reached. */
export const FRIENDLY_ERROR = "Something went wrong. Please try again later.";

/** Types `value` into the input matching `selector`, like a user would. */
export function type(
  fixture: ComponentFixture<unknown>,
  selector: string,
  value: string,
): void {
  const input = query<HTMLInputElement>(fixture, selector);
  input.value = value;
  input.dispatchEvent(new Event("input"));
  fixture.detectChanges();
}

/** Chooses `file` in the file input matching `selector`. */
export function chooseFile(
  fixture: ComponentFixture<unknown>,
  selector: string,
  file: File,
): void {
  const input = query<HTMLInputElement>(fixture, selector);
  const transfer = new DataTransfer();
  transfer.items.add(file);
  input.files = transfer.files;
  input.dispatchEvent(new Event("change"));
  fixture.detectChanges();
}

/**
 * Clicks the last button whose text contains `label` (a form's submit button
 * comes after the tab with the same name).
 */
export function clickButton(
  fixture: ComponentFixture<unknown>,
  label: string,
): void {
  const button = buttons(fixture)
    .filter((b) => b.textContent?.includes(label))
    .pop();
  if (!button) throw new Error(`no button "${label}" on the page`);
  button.click();
  fixture.detectChanges();
}

export function buttons(
  fixture: ComponentFixture<unknown>,
): HTMLButtonElement[] {
  return Array.from(
    (fixture.nativeElement as HTMLElement).querySelectorAll("button"),
  );
}

export function query<T extends Element>(
  fixture: ComponentFixture<unknown>,
  selector: string,
): T {
  const element = (fixture.nativeElement as HTMLElement).querySelector<T>(
    selector,
  );
  if (!element) throw new Error(`no element "${selector}" on the page`);
  return element;
}

/** All the text shown by the component. */
export function text(fixture: ComponentFixture<unknown>): string {
  fixture.detectChanges();
  return (fixture.nativeElement as HTMLElement).textContent ?? "";
}
