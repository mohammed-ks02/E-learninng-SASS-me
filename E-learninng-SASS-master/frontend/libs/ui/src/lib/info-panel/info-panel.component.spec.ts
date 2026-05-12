import { TestBed } from '@angular/core/testing';
import { InfoPanelComponent } from './info-panel.component';

describe('InfoPanelComponent', () => {
  it('renders the provided panel copy', async () => {
    await TestBed.configureTestingModule({
      imports: [InfoPanelComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(InfoPanelComponent);
    fixture.componentRef.setInput('title', 'Backend alignment');
    fixture.componentRef.setInput(
      'body',
      'Bound to the documented service surface.',
    );
    fixture.componentRef.setInput('bullets', ['Gateway on localhost:8090']);
    fixture.componentRef.setInput('badge', 'route ready');
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Backend alignment');
    expect(fixture.nativeElement.textContent).toContain(
      'Gateway on localhost:8090',
    );
  });
});
