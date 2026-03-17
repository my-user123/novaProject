import { createContext, useContext, useEffect, useState, ReactNode } from 'react';
import { categoryApi } from '../api/category';
import { Category } from '../types';

interface CategoryContextValue {
    categories: Category[];
}

const CategoryContext = createContext<CategoryContextValue>({ categories: [] });

export function CategoryProvider({ children }: { children: ReactNode }) {
    const [categories, setCategories] = useState<Category[]>([]);

    useEffect(() => {
        categoryApi.list()
            .then(res => {
                const list: Category[] = res.data || [];
                list.sort((a, b) => (b.sort ?? 0) - (a.sort ?? 0));
                setCategories(list);
            })
            .catch(() => { });
    }, []);

    return (
        <CategoryContext.Provider value={{ categories }}>
            {children}
        </CategoryContext.Provider>
    );
}

export const useCategories = () => useContext(CategoryContext);
