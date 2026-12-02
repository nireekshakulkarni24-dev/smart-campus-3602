package com.smartcampus.model;
public class LibraryBook {
    private final String title,author,isbn; private int available;
    public LibraryBook(String title,String author,String isbn,int available){this.title=title;this.author=author;this.isbn=isbn;this.available=available;}
    public boolean borrow(){ if(available<=0)return false; available--; return true; }
    public void giveBack(){ available++; }
    public String getTitle(){return title;} public String getAuthor(){return author;} public String getIsbn(){return isbn;} public int getAvailable(){return available;}
}
