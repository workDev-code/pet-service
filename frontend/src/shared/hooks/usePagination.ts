import { useEffect, useState } from 'react';

/** Zero-based page index for a paginated query. */
export function usePagination() {
  const [page, setPage] = useState(0);
  return { page, setPage };
}

/** Steps back to the last available page when the current page disappears (e.g. after deleting rows). */
export function useClampPage(page: number, totalPages: number | undefined, setPage: (page: number) => void) {
  useEffect(() => {
    if (totalPages !== undefined && page > 0 && page >= totalPages) {
      setPage(Math.max(0, totalPages - 1));
    }
  }, [page, totalPages, setPage]);
}
