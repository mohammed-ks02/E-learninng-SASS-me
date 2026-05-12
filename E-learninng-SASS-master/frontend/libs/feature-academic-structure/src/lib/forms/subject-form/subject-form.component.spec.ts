import { TestBed } from '@angular/core/testing';
import { SubjectFormComponent } from './subject-form.component';

describe('SubjectFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SubjectFormComponent],
    }).compileComponents();
  });

  it('requires a positive coefficient before emit', () => {
    const fixture = TestBed.createComponent(SubjectFormComponent);
    const component = fixture.componentInstance;
    const submittedSpy = jest.fn();
    component.submitted.subscribe(submittedSpy);

    component['form'].setValue({
      name: 'Mathematics',
      code: 'MATH',
      coefficient: '0',
    });
    component['submit']();

    expect(submittedSpy).not.toHaveBeenCalled();
  });

  it('normalizes optional code values when submit succeeds', () => {
    const fixture = TestBed.createComponent(SubjectFormComponent);
    const component = fixture.componentInstance;
    const submittedSpy = jest.fn();
    component.submitted.subscribe(submittedSpy);

    component['form'].setValue({
      name: 'Mathematics',
      code: '   ',
      coefficient: '2',
    });
    component['submit']();

    expect(submittedSpy).toHaveBeenCalledWith({
      name: 'Mathematics',
      code: null,
      coefficient: 2,
    });
  });
});
