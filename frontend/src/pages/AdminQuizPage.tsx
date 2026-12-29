import { useEffect, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import StatePanel from '../components/ui/StatePanel';

interface Option { id?: string; text: string; correct: boolean }
interface Question { id?: string; categoryId: string; categoryName?: string; difficulty: string; question: string; explanation: string; publicationState?: string; active?: boolean; options: Option[] }
interface Category { id: string; name: string }
const newQuestion = (categoryId = ''): Question => ({ categoryId, difficulty: 'EASY', question: '', explanation: '', options: [{ text: '', correct: true }, { text: '', correct: false }] });

async function jsonResponse<T>(response: Response): Promise<T> {
  const value = await response.json().catch(() => ({})) as { message?: string };
  if (!response.ok) throw new Error(value.message ?? 'The quiz question could not be saved.');
  return value as T;
}

export default function AdminQuizPage() {
  const { request } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [categories, setCategories] = useState<Category[]>([]);
  const [items, setItems] = useState<Question[]>([]);
  const [drafts, setDrafts] = useState<Question[]>([]);
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [reload, setReload] = useState(0);

  useEffect(() => {
    let active = true; setLoading(true); setError('');
    void Promise.all([
      request('/admin/quizzes/categories').then(jsonResponse<Category[]>),
      request('/admin/quizzes').then(jsonResponse<Question[]>),
    ]).then(([categoryRows, questionRows]) => { if (active) { setCategories(categoryRows); setItems(questionRows); } })
      .catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Quiz content could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [request, reload]);

  useEffect(() => {
    if (loading || open || searchParams.get('new') !== '1') return;
    setDrafts([newQuestion(categories[0]?.id ?? '')]); setOpen(true); setSearchParams({});
  }, [categories, loading, open, searchParams, setSearchParams]);

  function beginNew() { setDrafts([newQuestion(categories[0]?.id ?? '')]); setOpen(true); setError(''); setNotice(''); }
  function edit(item: Question) { setDrafts([{ ...item, options: item.options.map((option) => ({ ...option })) }]); setOpen(true); setError(''); setNotice(''); }
  function updateQuestion(index: number, key: keyof Question, value: string) {
    setDrafts((current) => current.map((item, itemIndex) => itemIndex === index ? { ...item, [key]: value } : item));
  }
  function updateOption(questionIndex: number, optionIndex: number, key: keyof Option, value: string | boolean) {
    setDrafts((current) => current.map((question, index) => index !== questionIndex ? question : {
      ...question, options: question.options.map((option, choiceIndex) => {
        if (key === 'correct') return { ...option, correct: choiceIndex === optionIndex };
        return choiceIndex === optionIndex ? { ...option, [key]: value } : option;
      }),
    }));
  }
  function addOption(index: number) { setDrafts((current) => current.map((item, i) => i === index && item.options.length < 8 ? { ...item, options: [...item.options, { text: '', correct: false }] } : item)); }
  function removeOption(questionIndex: number, optionIndex: number) {
    setDrafts((current) => current.map((item, i) => {
      if (i !== questionIndex || item.options.length <= 2) return item;
      const options = item.options.filter((_, index) => index !== optionIndex);
      if (!options.some((option) => option.correct)) options[0] = { ...options[0], correct: true };
      return { ...item, options };
    }));
  }
  function addQuestion() { setDrafts((current) => current.length < 30 ? [...current, newQuestion(categories[0]?.id ?? '')] : current); }
  function removeQuestion(index: number) { setDrafts((current) => current.length > 1 ? current.filter((_, itemIndex) => itemIndex !== index) : current); }
  async function save(event: FormEvent | undefined, publicationState: 'DRAFT' | 'PUBLISHED') {
    event?.preventDefault();
    const invalid = drafts.find((item) => item.options.filter((option) => option.correct).length !== 1 || item.options.some((option) => !option.text.trim()));
    if (invalid) { setError('Add each answer option and select one correct answer for every question.'); return; }
    setBusy(true); setError(''); setNotice('');
    try {
      if (drafts[0]?.id) {
        const question = { categoryId: drafts[0].categoryId, difficulty: drafts[0].difficulty, question: drafts[0].question, explanation: drafts[0].explanation, publicationState, options: drafts[0].options.map((option) => ({ text: option.text, correct: option.correct })) };
        await jsonResponse<Question>(await request(`/admin/quizzes/${drafts[0].id}`, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(question) }));
      } else {
        const questions = drafts.map((question) => ({ categoryId: question.categoryId, difficulty: question.difficulty, question: question.question, explanation: question.explanation, options: question.options, publicationState }));
        await jsonResponse<Question[]>(await request('/admin/quizzes/batch', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ questions }) }));
      }
      setNotice(publicationState === 'PUBLISHED' ? 'Quiz questions published.' : 'Quiz questions saved as drafts.'); setOpen(false); setDrafts([]); setReload((value) => value + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Quiz questions could not be saved.'); }
    finally { setBusy(false); }
  }
  async function remove(item: Question) {
    if (!window.confirm(`Remove “${item.question}” from the public quiz?`)) return;
    try { const response = await request(`/admin/quizzes/${item.id}`, { method: 'DELETE' }); if (!response.ok && response.status !== 204) await jsonResponse(response); setNotice('Question removed.'); setReload((value) => value + 1); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'Question could not be removed.'); }
  }

  return <div className="admin-page desk-quiz-page"><p className="eyebrow">Admin desk · Quiz</p><h1>Quiz questions</h1><p className="admin-page__intro">Add questions and answer choices together. Correct answers stay private until someone submits a quiz.</p>
    {error && <StatePanel kind="error" title="Could not complete that action" detail={error} />}{notice && <p className="culture-admin__notice" role="status">{notice}</p>}
    {!open && <div className="desk-content-list"><div className="desk-content-list__heading"><h2>Question bank</h2><button type="button" className="button button--primary" onClick={beginNew}>Add questions</button></div>
      {loading ? <StatePanel kind="loading" title="Loading questions" detail="Getting the latest quiz content." /> : items.length ? <ul>{items.map((item) => <li key={item.id}><div><strong>{item.question}</strong><span>{item.categoryName} · {item.difficulty.toLowerCase()}</span><small>{item.publicationState === 'PUBLISHED' ? 'Published' : 'Saved draft'}</small></div><div className="desk-content-list__actions"><button type="button" className="button button--secondary" onClick={() => edit(item)}>Edit</button><button type="button" className="button button--quiet" onClick={() => void remove(item)}>Remove</button></div></li>)}</ul> : <StatePanel kind="empty" title="No quiz questions yet" detail="Add questions and answer choices to start a question bank." />}
    </div>}
    {open && <form className="desk-quiz-form" onSubmit={(event) => void save(event, 'DRAFT')}>
      <div className="desk-content-list__heading"><div><p className="eyebrow">{drafts[0]?.id ? 'Edit question' : 'New questions'}</p><h2>Question set</h2></div><button className="button button--quiet" type="button" onClick={() => setOpen(false)}>Cancel</button></div>
      {drafts.map((item, index) => <section className="desk-quiz-question" key={item.id ?? index}><div className="desk-quiz-question__heading"><h3>Question {index + 1}</h3>{drafts.length > 1 && <button type="button" className="button button--quiet" onClick={() => removeQuestion(index)}>Remove question</button>}</div>
        <div className="desk-quiz-question__meta"><label className="form-field"><span>Category</span><select required value={item.categoryId} onChange={(event) => updateQuestion(index, 'categoryId', event.target.value)}><option value="">Choose a category</option>{categories.map((category) => <option value={category.id} key={category.id}>{category.name}</option>)}</select></label><label className="form-field"><span>Difficulty</span><select value={item.difficulty} onChange={(event) => updateQuestion(index, 'difficulty', event.target.value)}><option value="EASY">Easy</option><option value="MEDIUM">Medium</option><option value="HARD">Hard</option></select></label></div>
        <label className="form-field"><span>Question</span><textarea required rows={3} value={item.question} onChange={(event) => updateQuestion(index, 'question', event.target.value)} /></label>
        <fieldset className="desk-quiz-options"><legend>Answer options</legend>{item.options.map((option, optionIndex) => <div key={option.id ?? optionIndex}><input aria-label={`Answer option ${optionIndex + 1}`} required value={option.text} onChange={(event) => updateOption(index, optionIndex, 'text', event.target.value)} /><label><input type="radio" name={`correct-${index}`} checked={option.correct} onChange={() => updateOption(index, optionIndex, 'correct', true)} /> Correct answer</label>{item.options.length > 2 && <button type="button" className="button button--quiet" onClick={() => removeOption(index, optionIndex)}>Remove</button>}</div>)}</fieldset>
        <button type="button" className="button button--secondary" disabled={item.options.length >= 8} onClick={() => addOption(index)}>Add answer option</button>
        <label className="form-field"><span>Explanation (optional)</span><textarea rows={2} value={item.explanation} onChange={(event) => updateQuestion(index, 'explanation', event.target.value)} /></label>
      </section>)}
      {!drafts[0]?.id && <button type="button" className="button button--secondary" disabled={drafts.length >= 30} onClick={addQuestion}>Add another question</button>}
      <div className="culture-admin__actions"><button type="submit" className="button button--secondary" disabled={busy}>{busy ? 'Saving…' : 'Save drafts'}</button><button type="button" className="button button--primary" disabled={busy} onClick={(event) => { if (event.currentTarget.form?.reportValidity()) void save(undefined, 'PUBLISHED'); }}>Publish</button></div>
    </form>}
  </div>;
}
