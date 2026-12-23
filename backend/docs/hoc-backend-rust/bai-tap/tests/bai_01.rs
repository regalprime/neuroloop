use hoc_rust::bai_01::*;

#[test]
fn doi_phut_dung() {
    assert_eq!(doi_phut(135), "2h15p");
    assert_eq!(doi_phut(45), "0h45p");
    assert_eq!(doi_phut(0), "0h0p");
}

#[test]
fn tong_so_chan_dung() {
    assert_eq!(tong_so_chan(10), 30);
    assert_eq!(tong_so_chan(1), 0);
}

#[test]
fn fizzbuzz_dung() {
    assert_eq!(fizzbuzz(3), "Fizz");
    assert_eq!(fizzbuzz(10), "Buzz");
    assert_eq!(fizzbuzz(30), "FizzBuzz");
    assert_eq!(fizzbuzz(7), "7");
}
