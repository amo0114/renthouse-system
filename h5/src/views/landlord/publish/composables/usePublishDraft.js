import { watch, ref } from 'vue';

const DRAFT_KEY = 'landlord_publish_draft';

export function usePublishDraft(form) {
  const isSaving = ref(false);
  const isPending = ref(false);
  const hasDraft = ref(!!localStorage.getItem(DRAFT_KEY));

  const saveDraft = () => {
    // Only save if not in edit mode
    if (form.id) return;
    
    isPending.value = false;
    isSaving.value = true;
    try {
      const draftData = { ...form };
      localStorage.setItem(DRAFT_KEY, JSON.stringify(draftData));
      hasDraft.value = true;
    } catch (err) {
      console.error('Failed to save draft', err);
    } finally {
      // Small delay to make it visible to user that something happened
      setTimeout(() => {
        isSaving.value = false;
      }, 800);
    }
  };

  const loadDraft = () => {
    if (form.id) return;
    
    const saved = localStorage.getItem(DRAFT_KEY);
    if (saved) {
      try {
        const draft = JSON.parse(saved);
        return draft;
      } catch (err) {
        console.error('Failed to parse draft', err);
      }
    }
    return null;
  };

  const clearDraft = () => {
    localStorage.removeItem(DRAFT_KEY);
    hasDraft.value = false;
  };

  let timer = null;
  watch(form, () => {
    if (form.id) return;
    
    // As soon as content changes, mark it as pending (Waiting for debounce)
    isPending.value = true;
    
    if (timer) clearTimeout(timer);
    timer = setTimeout(() => {
      saveDraft();
    }, 1500); 
  }, { deep: true });

  return {
    isSaving,
    isPending,
    hasDraft,
    saveDraft,
    loadDraft,
    clearDraft
  };
}
