import { TestBed } from '@angular/core/testing';
import { StatCardComponent } from './stat-card.component';

describe('StatCardComponent', () => {
  it('renders the configured label and value', async () => {
    await TestBed.configureTestingModule({
      imports: [StatCardComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(StatCardComponent);
    fixture.componentRef.setInput('label', 'Gateway');
    fixture.componentRef.setInput('value', '8090');
    fixture.componentRef.setInput('note', 'Shared entry point');
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Gateway');
    expect(fixture.nativeElement.textContent).toContain('8090');
  });

  it('renders badge and trend metadata with the configured tone', async () => {
    await TestBed.configureTestingModule({
      imports: [StatCardComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(StatCardComponent);
    fixture.componentRef.setInput('label', 'Attendance');
    fixture.componentRef.setInput('value', '96%');
    fixture.componentRef.setInput('badge', 'Healthy');
    fixture.componentRef.setInput('badgeTone', 'success');
    fixture.componentRef.setInput('trendLabel', '+4 pts');
    fixture.componentRef.setInput('tone', 'success');
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;

    expect(root.textContent).toContain('Healthy');
    expect(root.textContent).toContain('+4 pts');
    expect(root.querySelector('.stat-card')?.classList.contains('tone-success')).toBe(true);
  });
});
