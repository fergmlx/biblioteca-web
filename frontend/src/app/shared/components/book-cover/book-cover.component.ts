import { Component, input, signal } from "@angular/core"

@Component({
  selector: "app-book-cover",
  host: { style: "display: contents" },
  templateUrl: "./book-cover.component.html",
})
export class BookCoverComponent {
  failed = signal<string | undefined>(undefined)
  image = input<string>()
  title = input.required<string>()
  color = input.required<string>()
  size = input<"small" | "medium" | "large">("medium")
}
