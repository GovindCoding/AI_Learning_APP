import {
  Component,
  Input,
  Output,
  EventEmitter,
  HostListener,
  ElementRef,
  inject
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { InterestCategory } from '../../types';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'app-searchable-multi-select',
  standalone: true,
  imports: [CommonModule, FormsModule, IconComponent],
  template: `
    <div class="relative w-full" [attr.aria-label]="label">
      @if (label) {
        <div class="flex items-center justify-between mb-1.5">
          <label [for]="inputId" class="text-xs font-semibold text-slate-400 block">
            {{ label }}
            @if (required) {
              <span class="text-rose-400">*</span>
            }
          </label>
          @if (selectedIds.length > 0) {
            <button
              type="button"
              (click)="clearAll($event)"
              class="text-[11px] font-semibold text-slate-400 hover:text-rose-400 transition-colors"
            >
              Clear all ({{ selectedIds.length }})
            </button>
          }
        </div>
      }

      <!-- Selected Chips + Search Input Combobox -->
      <div
        (click)="openDropdown()"
        [class]="'min-h-[44px] w-full bg-slate-100 dark:bg-slate-900/60 border rounded-xl px-3 py-2 flex flex-wrap items-center gap-1.5 cursor-text transition-colors ' +
          (isOpen ? 'border-neon-cyan ring-1 ring-neon-cyan/30' : 'border-borderBg-light dark:border-borderBg-dark')"
      >
        @for (item of selectedItems; track item.id) {
          <span class="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-neon-cyan/15 border border-neon-cyan/30 text-neon-cyan text-xs font-semibold">
            <span>{{ item.name }}</span>
            <button
              type="button"
              (click)="removeOption(item.id, $event)"
              [attr.aria-label]="'Remove ' + item.name"
              class="hover:text-white focus:outline-none rounded"
            >
              <app-icon name="x" className="w-3 h-3"></app-icon>
            </button>
          </span>
        }

        <input
          [id]="inputId"
          type="text"
          role="combobox"
          [attr.aria-expanded]="isOpen"
          [attr.aria-controls]="listboxId"
          [attr.aria-activedescendant]="activeOptionId"
          aria-autocomplete="list"
          [(ngModel)]="searchTerm"
          [ngModelOptions]="{standalone: true}"
          (focus)="openDropdown()"
          (input)="onSearchChange()"
          (keydown)="onKeyDown($event)"
          [placeholder]="selectedItems.length === 0 ? placeholder : 'Search more...'"
          class="flex-1 min-w-[140px] bg-transparent text-sm focus:outline-none placeholder:text-slate-400"
        />

        <button
          type="button"
          (click)="toggleDropdown($event)"
          [attr.aria-label]="isOpen ? 'Close options' : 'Open options'"
          class="text-slate-400 hover:text-neon-cyan p-0.5 ml-auto shrink-0"
        >
          <app-icon [name]="isOpen ? 'x' : 'search'" className="w-4 h-4"></app-icon>
        </button>
      </div>

      <!-- Dropdown Listbox -->
      @if (isOpen) {
        <div
          [id]="listboxId"
          role="listbox"
          aria-multiselectable="true"
          class="absolute left-0 right-0 mt-1.5 max-h-64 overflow-y-auto rounded-2xl bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark shadow-2xl z-50 p-2 space-y-2"
        >
          @if (filteredOptions.length === 0) {
            <div class="py-4 px-3 text-center text-xs text-slate-400">
              No matching interests found for "{{ searchTerm }}".
            </div>
          } @else {
            @for (group of groupedFilteredOptions; track group.type) {
              <div>
                <div class="px-2.5 py-1 text-[10px] font-extrabold uppercase tracking-wider text-neon-violet">
                  {{ formatGroupTitle(group.type) }}
                </div>
                <div class="space-y-0.5">
                  @for (opt of group.items; track opt.id) {
                    <button
                      type="button"
                      role="option"
                      [id]="'opt-' + inputId + '-' + opt.id"
                      [attr.aria-selected]="isSelected(opt.id)"
                      (click)="toggleOption(opt.id, $event)"
                      [class]="'w-full text-left px-3 py-2 rounded-xl text-xs flex items-center justify-between gap-2 transition-colors ' +
                        (isHighlighted(opt.id) ? 'bg-neon-cyan/15 text-neon-cyan ' : 'hover:bg-slate-100 dark:hover:bg-slate-800/70 ') +
                        (isSelected(opt.id) ? 'font-semibold text-neon-cyan' : 'text-slate-700 dark:text-slate-200')"
                    >
                      <div class="min-w-0">
                        <div class="truncate">{{ opt.name }}</div>
                        @if (opt.description) {
                          <div class="text-[10px] text-slate-400 truncate">{{ opt.description }}</div>
                        }
                      </div>
                      @if (isSelected(opt.id)) {
                        <app-icon name="check-circle-2" className="w-4 h-4 text-neon-emerald shrink-0"></app-icon>
                      }
                    </button>
                  }
                </div>
              </div>
            }
          }
        </div>
      }
    </div>
  `
})
export class SearchableMultiSelectComponent {
  private elementRef = inject(ElementRef);
  private static nextInstance = 0;
  private readonly instanceId = ++SearchableMultiSelectComponent.nextInstance;

  @Input() label: string = 'Interested In';
  @Input() placeholder: string = 'Search AI topics, tools, or learning modules...';
  @Input() required: boolean = false;
  @Input() options: InterestCategory[] = [];
  @Input() selectedIds: number[] = [];
  @Output() selectedIdsChange = new EventEmitter<number[]>();

  searchTerm: string = '';
  isOpen: boolean = false;
  highlightedIndex: number = -1;

  get inputId(): string {
    return `multi-select-${this.instanceId}`;
  }

  get listboxId(): string {
    return `multi-listbox-${this.instanceId}`;
  }

  get activeOptionId(): string | null {
    const flat = this.filteredOptions;
    if (this.highlightedIndex >= 0 && this.highlightedIndex < flat.length) {
      return `opt-${this.inputId}-${flat[this.highlightedIndex].id}`;
    }
    return null;
  }

  get selectedItems(): InterestCategory[] {
    const idSet = new Set(this.selectedIds);
    return this.options.filter(o => idSet.has(o.id));
  }

  get filteredOptions(): InterestCategory[] {
    const q = this.searchTerm.trim().toLowerCase();
    return this.options.filter(o => {
      if (o.active === false) return false;
      if (!q) return true;
      return (
        o.name.toLowerCase().includes(q) ||
        (o.description || '').toLowerCase().includes(q) ||
        this.formatGroupTitle(o.categoryType).toLowerCase().includes(q)
      );
    });
  }

  get groupedFilteredOptions(): Array<{ type: string; items: InterestCategory[] }> {
    const order = ['AI_LEARNING_TOPICS', 'TECHNICAL_LEARNING_RESOURCES', 'LEARNING_MODULES'];
    const map = new Map<string, InterestCategory[]>();
    for (const opt of this.filteredOptions) {
      const key = opt.categoryType || 'AI_LEARNING_TOPICS';
      if (!map.has(key)) map.set(key, []);
      map.get(key)!.push(opt);
    }
    const groups: Array<{ type: string; items: InterestCategory[] }> = [];
    for (const key of order) {
      const items = map.get(key);
      if (items && items.length > 0) {
        groups.push({ type: key, items });
        map.delete(key);
      }
    }
    for (const [key, items] of map.entries()) {
      groups.push({ type: key, items });
    }
    return groups;
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (this.isOpen && !this.elementRef.nativeElement.contains(event.target)) {
      this.isOpen = false;
      this.highlightedIndex = -1;
    }
  }

  openDropdown(): void {
    this.isOpen = true;
  }

  toggleDropdown(event: MouseEvent): void {
    event.stopPropagation();
    this.isOpen = !this.isOpen;
    if (!this.isOpen) {
      this.highlightedIndex = -1;
    }
  }

  onSearchChange(): void {
    this.isOpen = true;
    this.highlightedIndex = this.filteredOptions.length > 0 ? 0 : -1;
  }

  isSelected(id: number): boolean {
    return this.selectedIds.includes(id);
  }

  isHighlighted(id: number): boolean {
    const flat = this.filteredOptions;
    return this.highlightedIndex >= 0 && flat[this.highlightedIndex]?.id === id;
  }

  toggleOption(id: number, event?: Event): void {
    event?.stopPropagation();
    const next = this.isSelected(id)
      ? this.selectedIds.filter(item => item !== id)
      : Array.from(new Set([...this.selectedIds, id]));
    this.selectedIds = next;
    this.selectedIdsChange.emit(next);
  }

  removeOption(id: number, event?: Event): void {
    event?.stopPropagation();
    const next = this.selectedIds.filter(item => item !== id);
    this.selectedIds = next;
    this.selectedIdsChange.emit(next);
  }

  clearAll(event?: Event): void {
    event?.stopPropagation();
    this.selectedIds = [];
    this.selectedIdsChange.emit([]);
  }

  onKeyDown(event: KeyboardEvent): void {
    const flat = this.filteredOptions;
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      this.isOpen = true;
      if (flat.length > 0) {
        this.highlightedIndex = (this.highlightedIndex + 1) % flat.length;
      }
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      this.isOpen = true;
      if (flat.length > 0) {
        this.highlightedIndex = this.highlightedIndex <= 0 ? flat.length - 1 : this.highlightedIndex - 1;
      }
    } else if (event.key === 'Enter' && this.isOpen && this.highlightedIndex >= 0 && flat[this.highlightedIndex]) {
      event.preventDefault();
      this.toggleOption(flat[this.highlightedIndex].id);
    } else if (event.key === 'Escape') {
      this.isOpen = false;
      this.highlightedIndex = -1;
    } else if (event.key === 'Backspace' && !this.searchTerm && this.selectedIds.length > 0) {
      const next = this.selectedIds.slice(0, -1);
      this.selectedIds = next;
      this.selectedIdsChange.emit(next);
    }
  }

  formatGroupTitle(categoryType: string): string {
    switch (categoryType) {
      case 'AI_LEARNING_TOPICS':
        return 'AI Learning Topics';
      case 'TECHNICAL_LEARNING_RESOURCES':
        return 'Technical Learning Resources';
      case 'LEARNING_MODULES':
        return 'Learning Modules';
      default:
        return categoryType.replace(/_/g, ' ');
    }
  }
}
