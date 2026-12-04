package fr.sam.gptweb;
public final class DotsRouteTest {
  private static int checked=0;
  private static void test(String url,boolean expected){
    boolean actual=DotsRoute.contains(url);
    checked++;
    if(actual!=expected)
      throw new AssertionError("URL "+url+" expected "+expected+" actual "+actual);
  }
  public static void main(String[] args){
    test("https://chatgpt.com/dots",true);
    test("https://chatgpt.com/dots/",true);
    test("https://chatgpt.com/dots/agent",true);
    test("https://chatgpt.com/dots?foo=bar",true);
    test("https://chatgpt.com/dots#section",true);
    test("https://chatgpt.com/",false);
    test("https://chatgpt.com/c/123",false);
    test("https://chatgpt.com/dotson",false);
    test("https://other.example/dots",false);
    test("http://chatgpt.com/dots",false);
    test("https://chatgpt.com.evil.example/dots",false);
    test("javascript:alert(1)",false);
    test("",false);
    test(null,false);
    if(DotsRoute.zoomPercent()!=300)throw new AssertionError("zoom");
    checked++;
    System.out.println("DotsRoute PASS="+checked);
  }
}
