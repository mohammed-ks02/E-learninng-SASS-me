import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { EntityDrawerComponent } from './entity-drawer.component';

@Component({
  imports: [EntityDrawerComponent],
  template: `
    <lib-entity-drawer
      [open]="true"
      title="Admission detail"
      summary="Candidate summary"
      size="wide"
      statusLabel="Pending"
      statusTone="warning"
      [facts]="facts"
      (closed)="recordClose()"
    >
      <div libEntityDrawerBody>Drawer body</div>
      <div libEntityDrawerFooter>Drawer footer</div>
    </lib-entity-drawer>
  `,
})
class EntityDrawerHostComponent {
  readonly facts = [
    {
      label: 'Candidate',
      value: 'Amina Diallo',
    },
  ];

  closeCount = 0;

  recordClose(): void {
    this.closeCount += 1;
  }
}

describe('EntityDrawerComponent', () => {
  it('renders facts, projected content, and closes from the drawer actions', async () => {
    await TestBed.configureTestingModule({
      imports: [EntityDrawerHostComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(EntityDrawerHostComponent);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;

    expect(root.textContent).toContain('Amina Diallo');
    expect(root.textContent).toContain('Drawer body');
    expect(root.textContent).toContain('Drawer footer');
    expect(root.querySelector('.size-wide')).not.toBeNull();

    clickButton(root, 'Close');

    expect(fixture.componentInstance.closeCount).toBe(1);
  });
});

function clickButton(root: HTMLElement, label: string): void {
  const button = Array.from(root.querySelectorAll('button')).find(
    (candidate) => candidate.textContent?.trim() === label,
  ) as HTMLButtonElement | undefined;

  expect(button).toBeDefined();
  button?.click();
}
