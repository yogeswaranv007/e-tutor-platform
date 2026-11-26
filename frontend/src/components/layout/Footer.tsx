import { GraduationCap } from "lucide-react";
import { Link } from "react-router-dom";

export function Footer() {
  return (
    <footer className="bg-navy-900 text-white">
      <div className="mx-auto grid max-w-7xl gap-8 px-4 py-12 sm:grid-cols-2 sm:px-6 lg:grid-cols-4 lg:px-8">
        <div>
          <Link to="/" className="flex items-center gap-2.5 text-xl font-bold">
            <GraduationCap className="h-7 w-7 text-brand-primary" aria-hidden="true" />
            <span>E-Tutor</span>
          </Link>
          <p className="mt-3 text-sm text-white/70">
            Live one-on-one tutoring with verified educators anytime, anywhere.
          </p>
        </div>

        <div className="space-y-2 text-sm">
          <h4 className="font-semibold text-white">Platform</h4>
          <ul className="space-y-1.5 text-white/80">
            <li><Link to="/" className="hover:text-brand-primary">Home</Link></li>
            <li><Link to="/about" className="hover:text-brand-primary">About Us</Link></li>
            <li><Link to="/tutors" className="hover:text-brand-primary">Find Tutor</Link></li>
            <li><Link to="/#pricing" className="hover:text-brand-primary">Pricing</Link></li>
          </ul>
        </div>

        <div className="space-y-2 text-sm">
          <h4 className="font-semibold text-white">Legal</h4>
          <ul className="space-y-1.5 text-white/80">
            <li><Link to="/about" className="hover:text-brand-primary">Privacy Policy</Link></li>
            <li><Link to="/about" className="hover:text-brand-primary">Terms of Service</Link></li>
            <li><Link to="/refund-policy" className="hover:text-brand-primary">Refund Policy</Link></li>
          </ul>
        </div>

        <div className="space-y-2 text-sm">
          <h4 className="font-semibold text-white">Support</h4>
          <p className="text-white/80">students-support@etutor.in</p>
        </div>
      </div>

      <div className="border-t border-white/10">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 px-4 py-4 text-xs text-white/70 sm:flex-row sm:px-6 lg:px-8">
          <span>Copyright &copy; {new Date().getFullYear()} E-Tutor.in</span>
          <span>students-support@etutor.in</span>
        </div>
      </div>
    </footer>
  );
}
